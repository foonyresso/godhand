class_name UnitAi
extends RefCounted
## Поведінка юніта за тік: таймери, перепошук цілі (порціями), рух/атака.
## Гарячий цикл симуляції: саме його варто переписувати на Rust першим.

const AI_SLICES := 4   # перепошук цілі робить кожен 4-й юніт за тік

var _u: UnitStore
var _h: HouseStore
var _db: UnitDb
var _move: MovementSystem
var _target: TargetingSystem
var _attack: AttackSystem


func _init(units: UnitStore, houses: HouseStore, db: UnitDb, move: MovementSystem, target: TargetingSystem, attack: AttackSystem) -> void:
	_u = units
	_h = houses
	_db = db
	_move = move
	_target = target
	_attack = attack


func update_all(dt: float, tick_no: int) -> void:
	var u := _u
	var slice := tick_no % AI_SLICES
	for i in u.hi:
		var a := u.alive[i]
		if a == UnitStore.FREE:
			continue
		if a == UnitStore.DYING:
			u.dying[i] -= dt
			if u.dying[i] <= 0.0:
				u.release(i)
			continue
		u.cd[i] -= dt
		u.flash[i] -= dt
		u.atk_t[i] += dt
		if u.atk_pend[i] > 0.0:
			u.atk_pend[i] -= dt
			if u.atk_pend[i] <= 0.0:
				u.atk_pend[i] = -1.0
				_attack.execute(i)
		if i % AI_SLICES == slice:
			_target.retarget(i)
		_act(i, dt)


func _act(i: int, dt: float) -> void:
	var u := _u
	var db := _db
	var t := u.utype[i]
	var p := u.pos[i]
	var spd := db.speed[t]
	var locked: bool = u.atk_t[i] < db.attack_lock[t]
	var moved := _move.knockback(i, dt)

	# перевірка цілі
	var tt := u.tgt_type[i]
	var tp := Vector2.ZERO
	var trad := AttackSystem.UNIT_RADIUS
	if tt == UnitStore.T_UNIT:
		var j := u.tgt_id[i]
		if not u.is_live(j, u.tgt_gen[i]):
			tt = UnitStore.T_NONE
			u.tgt_type[i] = UnitStore.T_NONE
		else:
			tp = u.pos[j]
	elif tt == UnitStore.T_HOUSE:
		var h := u.tgt_id[i]
		if not _h.alive[h]:
			tt = UnitStore.T_NONE
			u.tgt_type[i] = UnitStore.T_NONE
		else:
			tp = _h.pos[h]
			trad = AttackSystem.HOUSE_RADIUS

	if tt == UnitStore.T_NONE:
		moved += _move.wander(i, dt)
		u.vel[i] = moved / dt
		return

	var to := tp - p
	var d := to.length()
	var edge := d - trad
	var dir := to / maxf(d, 0.01)
	if absf(dir.x) > 0.1 and (not locked or u.atk_pend[i] > 0.0):
		u.face_left[i] = 1 if dir.x < 0.0 else 0
	if not locked:
		if db.ranged[t] == 1:
			moved += _act_ranged(i, t, dir, edge, tt, spd, dt)
		else:
			moved += _act_melee(i, t, tp, p, edge, trad, spd, dt)
	u.vel[i] = moved / dt


func _act_melee(i: int, t: int, tp: Vector2, p: Vector2, edge: float, trad: float, spd: float, dt: float) -> Vector2:
	if edge > _db.reach[t]:
		# підходимо до своєї точки на колі навколо цілі, щоб не збиватись в купу
		var aim := tp + Vector2.from_angle(_u.phase[i]) * (trad + 4.0)
		var ad := aim - p
		var al := ad.length()
		if al > 1.0:
			return _move.step(i, ad / al * spd * dt)
	elif _u.cd[i] <= 0.0:
		_attack.start(i)
	return Vector2.ZERO


func _act_ranged(i: int, t: int, dir: Vector2, edge: float, tt: int, spd: float, dt: float) -> Vector2:
	var moved := Vector2.ZERO
	var rng: float = _db.shoot_range[t]
	if edge > rng * 0.92:
		moved = _move.step(i, dir * spd * dt)
	elif tt == UnitStore.T_UNIT and edge < _db.keep_away[t]:
		moved = _move.step(i, -dir * spd * 0.8 * dt)
	if edge <= rng and _u.cd[i] <= 0.0:
		_attack.start(i)
	return moved
