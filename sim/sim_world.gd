class_name SimWorld
extends RefCounted
## Чиста симуляція: юніти, будинки, снаряди, дерева.
## Жодних вузлів і рендера. Дані юнітів лежать у масивах (SoA), цілі шукаються
## через просторову сітку, а AI-пошук цілі оновлюється порціями (AI_SLICES).
## Візуал лише читає ці масиви й забирає `events`. Цей файл можна переписати
## на Rust (GDExtension) з тим самим набором полів.

enum Kind { SWORD, ARCHER }
enum Ev { HIT, DEATH, SPAWN, HOUSE_DEAD, TREE_BURN, MISS }


const FACTIONS := 2
const AI_SLICES := 4
const DEATH_TIME := 1.2
const UNIT_RADIUS := 6.0
const HOUSE_RADIUS := 28.0
const HOUSE_HP := 500.0
const GRID_CELL := 64.0
const MAX_EVENTS := 400

# Параметри за видом юніта: [мечник, лучник]
const HP := [70.0, 38.0]
const DMG := [11.0, 8.0]
const COOLDOWN := [0.7, 1.3]
const SPEED := [52.0, 46.0]
const SIGHT := [220.0, 260.0]
const REACH := [16.0, 0.0]
const SHOOT_RANGE := [0.0, 170.0]
# Тривалість анімації удару, затримка до моменту влучання/пострілу, час нерухомості
const ATTACK_ANIM := [0.55, 0.62]
const HIT_DELAY := [0.24, 0.36]
const ATTACK_LOCK := [0.45, 0.5]
const KEEP_AWAY := 45.0           # лучник відступає, якщо ворог ближче
const ARROW_SPEED := 280.0

# Карта
var land := PackedByteArray()
var map_w := 0
var map_h := 0
var px := 4.0
var world_size := Vector2.ZERO

# --- Юніти (SoA) ---
var cap := 0
var hi := 0                         # верхня межа використаних слотів
var alive := PackedByteArray()      # 0 вільний, 1 живий, 2 помирає
var gen := PackedInt32Array()       # лічильник поколінь слота
var fac := PackedByteArray()
var kind := PackedByteArray()
var pos := PackedVector2Array()
var vel := PackedVector2Array()     # швидкість за останній тік (для візуалу)
var kb := PackedVector2Array()
var home := PackedVector2Array()
var goal := PackedVector2Array()    # ціль блукання
var hp := PackedFloat32Array()
var cd := PackedFloat32Array()
var flash := PackedFloat32Array()
var dying := PackedFloat32Array()
var wait := PackedFloat32Array()
var phase := PackedFloat32Array()   # випадкова фаза: кут підходу й анімація
var face_left := PackedByteArray()
var atk_t := PackedFloat32Array()      # час від початку останнього удару (для анімації)
var atk_pend := PackedFloat32Array()   # скільки лишилось до влучання (<0 — нема)
var tgt_type := PackedByteArray()   # 0 нема, 1 юніт, 2 дім
var tgt_id := PackedInt32Array()
var tgt_gen := PackedInt32Array()
var _free := PackedInt32Array()

var count := [0, 0]                 # живих юнітів на фракцію

# --- Будинки ---
var h_alive: Array = []
var h_fac: Array = []
var h_pos: Array = []
var h_hp: Array = []
var h_timer: Array = []
var h_flash: Array = []

# --- Дерева ---
var tree_pos := PackedVector2Array()
var tree_alive := PackedByteArray()
var tree_variant := PackedByteArray()

# --- Снаряди (стрілки) ---
var pc := 0
var p_from := PackedVector2Array()
var p_to := PackedVector2Array()
var p_t := PackedFloat32Array()
var p_dur := PackedFloat32Array()
var p_dmg := PackedFloat32Array()
var p_ttype := PackedByteArray()
var p_tid := PackedInt32Array()
var p_tgen := PackedInt32Array()

var events: Array = []              # [тип, x, y, додатково]
var tick_no := 0
var _grids: Array = []
var _flat := PackedInt32Array()   # слоти живих юнітів, по cap на фракцію
var _list_n := [0, 0]


func _init(p_land: PackedByteArray, p_map_w: int, p_map_h: int, p_px: float) -> void:
	land = p_land
	map_w = p_map_w
	map_h = p_map_h
	px = p_px
	world_size = Vector2(map_w * px, map_h * px)
	for f in FACTIONS:
		var g := SpatialGrid.new()
		g.setup(world_size, GRID_CELL)
		_grids.append(g)
	_ensure(1024)
	_ensure_proj(512)


# ------------------------------------------------------------------ API

func is_land(p: Vector2) -> bool:
	var tx := int(floorf(p.x / px))
	var ty := int(floorf(p.y / px))
	if tx < 0 or ty < 0 or tx >= map_w or ty >= map_h:
		return false
	return land[ty * map_w + tx] == 1


func set_trees(positions: PackedVector2Array, variants: PackedByteArray) -> void:
	tree_pos = positions
	tree_variant = variants
	tree_alive.resize(positions.size())
	tree_alive.fill(1)


func can_place_house(p: Vector2) -> bool:
	for off in [Vector2.ZERO, Vector2(30, 0), Vector2(-30, 0), Vector2(0, 20), Vector2(0, -20)]:
		if not is_land(p + off):
			return false
	for i in h_alive.size():
		if h_alive[i] and p.distance_to(h_pos[i]) < 110.0:
			return false
	return true


func place_house(f: int, p: Vector2) -> int:
	if not can_place_house(p):
		return -1
	for i in tree_pos.size():
		if tree_alive[i] and tree_pos[i].distance_to(p) < 42.0:
			tree_alive[i] = 0
	h_alive.append(true)
	h_fac.append(f)
	h_pos.append(p)
	h_hp.append(HOUSE_HP)
	h_timer.append(1.0)
	h_flash.append(0.0)
	return h_alive.size() - 1


func spawn_unit(f: int, k: int, p: Vector2, home_pos: Vector2) -> int:
	var i := _alloc()
	alive[i] = 1
	gen[i] += 1
	fac[i] = f
	kind[i] = k
	pos[i] = p
	vel[i] = Vector2.ZERO
	kb[i] = Vector2.ZERO
	home[i] = home_pos
	goal[i] = p
	hp[i] = HP[k]
	cd[i] = randf() * 0.5
	flash[i] = 0.0
	dying[i] = 0.0
	wait[i] = randf() * 2.0
	phase[i] = randf() * TAU
	face_left[i] = 0
	atk_t[i] = 99.0
	atk_pend[i] = -1.0
	tgt_type[i] = 0
	count[f] += 1
	return i


## Натовп для тесту продуктивності: n юнітів фракції f навколо точки.
func spawn_crowd(f: int, n: int, center: Vector2, spread: float) -> void:
	var made := 0
	var tries := 0
	while made < n and tries < n * 10:
		tries += 1
		var p := center + Vector2(randf_range(-spread, spread), randf_range(-spread, spread) * 0.75)
		if not is_land(p):
			continue
		spawn_unit(f, Kind.SWORD if randf() < 0.55 else Kind.ARCHER, p, center)
		made += 1


func clear_units_and_houses() -> void:
	for i in hi:
		alive[i] = 0
	_free.clear()
	hi = 0
	count = [0, 0]
	pc = 0
	h_alive.clear()
	h_fac.clear()
	h_pos.clear()
	h_hp.clear()
	h_timer.clear()
	h_flash.clear()


## Вибух метеорита: шкода по площі, відкидання, знищення дерев.
func blast(w: Vector2, r: float) -> void:
	for i in hi:
		if alive[i] != 1:
			continue
		var d := pos[i].distance_to(w)
		if d >= r:
			continue
		var k := 1.0 - d / r
		var dir := (pos[i] - w).normalized() if d > 0.5 else Vector2.RIGHT.rotated(phase[i])
		kb[i] += dir * (140.0 + 300.0 * k)
		damage_unit(i, lerpf(35.0, 160.0, k), w)
	for h in h_alive.size():
		if not h_alive[h]:
			continue
		var d := (h_pos[h] as Vector2).distance_to(w)
		if d < r + HOUSE_RADIUS * 0.5:
			damage_house(h, lerpf(80.0, 400.0, clampf(1.0 - d / r, 0.0, 1.0)))
	for t in tree_pos.size():
		if tree_alive[t] == 1 and tree_pos[t].distance_to(w) < r * 0.85:
			tree_alive[t] = 0
			_ev(Ev.TREE_BURN, tree_pos[t].x, tree_pos[t].y)


func damage_unit(i: int, amount: float, from: Vector2) -> void:
	if alive[i] != 1:
		return
	hp[i] -= amount
	flash[i] = 0.12
	var d := pos[i] - from
	if d.length_squared() > 0.01:
		kb[i] += d.normalized() * 35.0
	_ev(Ev.HIT, pos[i].x, pos[i].y)
	if hp[i] <= 0.0:
		alive[i] = 2
		dying[i] = DEATH_TIME
		vel[i] = Vector2.ZERO
		count[fac[i]] -= 1
		_ev(Ev.DEATH, pos[i].x, pos[i].y)


func damage_house(h: int, amount: float) -> void:
	if not h_alive[h]:
		return
	h_hp[h] -= amount
	h_flash[h] = 0.12
	if h_hp[h] <= 0.0:
		h_alive[h] = false
		_ev(Ev.HOUSE_DEAD, (h_pos[h] as Vector2).x, (h_pos[h] as Vector2).y)


# ------------------------------------------------------------------ Тік

func tick(dt: float) -> void:
	tick_no += 1
	_rebuild_grids()
	var slice := tick_no % AI_SLICES
	for i in hi:
		var a := alive[i]
		if a == 0:
			continue
		if a == 2:
			dying[i] -= dt
			if dying[i] <= 0.0:
				alive[i] = 0
				_free.append(i)
			continue
		cd[i] -= dt
		flash[i] -= dt
		atk_t[i] += dt
		if atk_pend[i] > 0.0:
			atk_pend[i] -= dt
			if atk_pend[i] <= 0.0:
				atk_pend[i] = -1.0
				_exec_attack(i)
		if i % AI_SLICES == slice:
			_retarget(i)
		_act(i, dt)
	_update_houses(dt)
	_update_projectiles(dt)


func _rebuild_grids() -> void:
	_list_n = [0, 0]
	if _flat.size() < FACTIONS * cap:
		_flat.resize(FACTIONS * cap)
	for i in hi:
		if alive[i] == 1:
			var f := fac[i]
			_flat[f * cap + _list_n[f]] = i
			_list_n[f] += 1
	for f in FACTIONS:
		(_grids[f] as SpatialGrid).rebuild(pos, _flat, f * cap, _list_n[f])


func _retarget(i: int) -> void:
	var f := fac[i]
	var p := pos[i]
	var sight: float = SIGHT[kind[i]]
	var best := -1
	var bd := INF
	for ef in FACTIONS:
		if ef == f:
			continue
		var g := _grids[ef] as SpatialGrid
		var id := g.nearest(p, sight, pos)
		if id != -1 and g.best_d2 < bd:
			bd = g.best_d2
			best = id
	if best != -1:
		tgt_type[i] = 1
		tgt_id[i] = best
		tgt_gen[i] = gen[best]
		return
	# Ворогів поруч нема: йдемо до найближчого ворожого дому
	var bh := -1
	var hd := INF
	for h in h_alive.size():
		if h_alive[h] and h_fac[h] != f:
			var d := p.distance_squared_to(h_pos[h])
			if d < hd:
				hd = d
				bh = h
	if bh != -1:
		tgt_type[i] = 2
		tgt_id[i] = bh
	else:
		tgt_type[i] = 0


func _act(i: int, dt: float) -> void:
	var p := pos[i]
	var k := kind[i]
	var spd: float = SPEED[k]
	var moved := Vector2.ZERO

	var locked: bool = atk_t[i] < ATTACK_LOCK[k]

	# відкидання
	if kb[i].length_squared() > 1.0:
		moved += _step(i, kb[i] * dt)
		kb[i] *= maxf(0.0, 1.0 - 7.0 * dt)

	# перевірка цілі
	var tt := tgt_type[i]
	var tp := Vector2.ZERO
	var trad := UNIT_RADIUS
	if tt == 1:
		var j := tgt_id[i]
		if alive[j] != 1 or gen[j] != tgt_gen[i]:
			tt = 0
			tgt_type[i] = 0
		else:
			tp = pos[j]
	elif tt == 2:
		var h := tgt_id[i]
		if not h_alive[h]:
			tt = 0
			tgt_type[i] = 0
		else:
			tp = h_pos[h]
			trad = HOUSE_RADIUS

	if tt == 0:
		moved += _wander(i, dt)
	else:
		var to := tp - p
		var d := to.length()
		var edge := d - trad
		var dir := to / maxf(d, 0.01)
		if absf(dir.x) > 0.1:
			face_left[i] = 1 if dir.x < 0.0 else 0
		if locked:
			if absf(dir.x) > 0.1 and atk_pend[i] > 0.0:
				face_left[i] = 1 if dir.x < 0.0 else 0
		elif k == Kind.SWORD:
			if edge > REACH[k]:
				# підходимо до своєї точки на колі навколо цілі, щоб не збиватись в купу
				var aim := tp + Vector2.from_angle(phase[i]) * (trad + 4.0)
				var ad := aim - p
				var al := ad.length()
				if al > 1.0:
					moved += _step(i, ad / al * spd * dt)
			elif cd[i] <= 0.0:
				_start_attack(i)
		else:
			var rng: float = SHOOT_RANGE[k]
			if edge > rng * 0.92:
				moved += _step(i, dir * spd * dt)
			elif tt == 1 and edge < KEEP_AWAY:
				moved += _step(i, -dir * spd * 0.8 * dt)
			if edge <= rng and cd[i] <= 0.0:
				_start_attack(i)
	vel[i] = moved / dt


func _wander(i: int, dt: float) -> Vector2:
	var p := pos[i]
	var to := goal[i] - p
	var d := to.length()
	if d > 5.0:
		if absf(to.x) > 1.0:
			face_left[i] = 1 if to.x < 0.0 else 0
		return _step(i, to / d * SPEED[kind[i]] * 0.35 * dt)
	wait[i] -= dt
	if wait[i] <= 0.0:
		wait[i] = randf_range(1.5, 4.0)
		var g := home[i] + Vector2(randf_range(-110.0, 110.0), randf_range(-80.0, 80.0))
		goal[i] = g if is_land(g) else p
	return Vector2.ZERO


func _step(i: int, v: Vector2) -> Vector2:
	var p := pos[i]
	var np := p + v
	if is_land(np):
		pos[i] = np
		return v
	if is_land(Vector2(np.x, p.y)):
		pos[i] = Vector2(np.x, p.y)
		return Vector2(v.x, 0.0)
	if is_land(Vector2(p.x, np.y)):
		pos[i] = Vector2(p.x, np.y)
		return Vector2(0.0, v.y)
	return Vector2.ZERO


func _start_attack(i: int) -> void:
	var k := kind[i]
	cd[i] = COOLDOWN[k]
	atk_t[i] = 0.0
	atk_pend[i] = HIT_DELAY[k]


## Момент влучання/пострілу, синхронізований з анімацією.
func _exec_attack(i: int) -> void:
	if alive[i] != 1:
		return
	var tt := tgt_type[i]
	var tp := Vector2.ZERO
	if tt == 1:
		var j := tgt_id[i]
		if alive[j] != 1 or gen[j] != tgt_gen[i]:
			return
		tp = pos[j]
	elif tt == 2:
		if not h_alive[tgt_id[i]]:
			return
		tp = h_pos[tgt_id[i]]
	else:
		return
	var k := kind[i]
	if k == Kind.SWORD:
		var reach_now: float = REACH[k] + (HOUSE_RADIUS if tt == 2 else UNIT_RADIUS) + 8.0
		if pos[i].distance_to(tp) > reach_now:
			return   # ворог встиг відійти
		var dmg: float = DMG[k] * randf_range(0.85, 1.15)
		if tt == 1:
			damage_unit(tgt_id[i], dmg, pos[i])
		else:
			damage_house(tgt_id[i], dmg * 1.5)
	else:
		_shoot(i, tt, tp)


func _shoot(i: int, tt: int, tp: Vector2) -> void:
	_ensure_proj(pc + 1)
	var n := pc
	pc += 1
	p_from[n] = pos[i]
	p_to[n] = tp
	p_t[n] = 0.0
	p_dur[n] = maxf(0.25, pos[i].distance_to(tp) / ARROW_SPEED)
	p_dmg[n] = DMG[kind[i]] * randf_range(0.85, 1.15)
	p_ttype[n] = tt
	p_tid[n] = tgt_id[i]
	p_tgen[n] = tgt_gen[i]


func _update_projectiles(dt: float) -> void:
	var n := 0
	while n < pc:
		p_t[n] += dt
		if p_t[n] < p_dur[n]:
			n += 1
			continue
		# приземлилась
		var land_p := p_to[n]
		var hit := false
		if p_ttype[n] == 1:
			var j := p_tid[n]
			if alive[j] == 1 and gen[j] == p_tgen[n] and pos[j].distance_to(land_p) < 16.0:
				damage_unit(j, p_dmg[n], p_from[n])
				hit = true
		elif p_ttype[n] == 2:
			var h := p_tid[n]
			if h_alive[h]:
				damage_house(h, p_dmg[n])
				hit = true
		if not hit:
			_ev(Ev.MISS, land_p.x, land_p.y)
		# swap-remove
		pc -= 1
		if n != pc:
			p_from[n] = p_from[pc]
			p_to[n] = p_to[pc]
			p_t[n] = p_t[pc]
			p_dur[n] = p_dur[pc]
			p_dmg[n] = p_dmg[pc]
			p_ttype[n] = p_ttype[pc]
			p_tid[n] = p_tid[pc]
			p_tgen[n] = p_tgen[pc]


func _update_houses(dt: float) -> void:
	for h in h_alive.size():
		if not h_alive[h]:
			continue
		h_flash[h] -= dt
		h_timer[h] -= dt
		if h_timer[h] > 0.0:
			continue
		var f: int = h_fac[h]
		if count[f] >= Cfg.MAX_UNITS_PER_FACTION:
			h_timer[h] = 0.5
			continue
		h_timer[h] = Cfg.SPAWN_INTERVAL
		var hp_pos: Vector2 = h_pos[h]
		for attempt in 6:
			var p := hp_pos + Vector2(randf_range(-26.0, 26.0), randf_range(16.0, 34.0))
			if is_land(p):
				spawn_unit(f, Kind.SWORD if randf() < 0.55 else Kind.ARCHER, p, hp_pos)
				_ev(Ev.SPAWN, p.x, p.y, f)
				break


# ------------------------------------------------------------------ Службове

func _ev(t: int, x: float, y: float, extra: float = 0.0) -> void:
	if events.size() < MAX_EVENTS:
		events.append([t, x, y, extra])


func _alloc() -> int:
	if _free.size() > 0:
		var i := _free[_free.size() - 1]
		_free.resize(_free.size() - 1)
		return i
	if hi >= cap:
		_ensure(cap * 2)
	hi += 1
	return hi - 1


func _ensure(n: int) -> void:
	if n <= cap:
		return
	cap = n
	alive.resize(n)
	gen.resize(n)
	fac.resize(n)
	kind.resize(n)
	pos.resize(n)
	vel.resize(n)
	kb.resize(n)
	home.resize(n)
	goal.resize(n)
	hp.resize(n)
	cd.resize(n)
	flash.resize(n)
	dying.resize(n)
	wait.resize(n)
	phase.resize(n)
	face_left.resize(n)
	atk_t.resize(n)
	atk_pend.resize(n)
	tgt_type.resize(n)
	tgt_id.resize(n)
	tgt_gen.resize(n)


func _ensure_proj(n: int) -> void:
	if p_from.size() >= n:
		return
	var m := maxi(n, p_from.size() * 2)
	p_from.resize(m)
	p_to.resize(m)
	p_t.resize(m)
	p_dur.resize(m)
	p_dmg.resize(m)
	p_ttype.resize(m)
	p_tid.resize(m)
	p_tgen.resize(m)
