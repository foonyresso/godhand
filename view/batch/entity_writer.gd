class_name EntityWriter
extends RefCounted
## Збирає всі видимі сутності (юніти, дерева, будинки), сортує за Y і пише
## дані інстансів у буфери: основний (спрайти) та тіней. Викликається раз на тік.

const SCALE := 2.0
const Y_BUCKETS := 1800
const UNIT_CODE_LIMIT := 1000000      # коди: юніти < 1e6, дерева 1e6.., будинки 2e6..
const HOUSE_CODE := 2000000
const FLAG_MOVING := 1
const FLAG_FLASH := 2
const FLAG_FLIP := 4
const FLAG_SWAY := 8
const FLAG_ATTACK := 16
const FLAG_DEAD := 32

var sprites := InstanceBuffer.new()
var shadows := InstanceBuffer.new()
var count := 0

var _sim: SimWorld
var _shadow_uv: Vector4
var _sort := YSort.new(Y_BUCKETS)
var _codes := PackedInt32Array()
var _keys := PackedInt32Array()
var _sorted := PackedInt32Array()


func _init(sim: SimWorld, atlas: Atlas) -> void:
	_sim = sim
	_shadow_uv = atlas.uv("shadow")
	_resize(4096)


## Скільки інстансів потрібно щонайбільше (для росту MultiMesh).
func max_entities() -> int:
	return _sim.units.hi + _sim.trees.size() + _sim.houses.size() + 8


func capacity() -> int:
	return sprites.capacity


func grow(n: int) -> void:
	_resize(n)


func write() -> void:
	var s := _sim
	var u := s.units
	var n := 0
	for i in u.hi:
		if u.alive[i] != UnitStore.FREE:
			_codes[n] = i
			_keys[n] = clampi(int(u.pos[i].y * Cfg.TILT), 0, Y_BUCKETS)
			n += 1
	for t in s.trees.size():
		if s.trees.alive[t] == 1:
			_codes[n] = UNIT_CODE_LIMIT + t
			_keys[n] = clampi(int(s.trees.pos[t].y * Cfg.TILT), 0, Y_BUCKETS)
			n += 1
	for h in s.houses.size():
		if s.houses.alive[h]:
			_codes[n] = HOUSE_CODE + h
			_keys[n] = clampi(int(s.houses.pos[h].y * Cfg.TILT), 0, Y_BUCKETS)
			n += 1
	_sort.sort(_codes, _keys, n, _sorted)
	for k in n:
		var code := _sorted[k]
		if code < UNIT_CODE_LIMIT:
			_write_unit(k, code)
		elif code < HOUSE_CODE:
			_write_tree(k, code - UNIT_CODE_LIMIT)
		else:
			_write_house(k, code - HOUSE_CODE)
	count = n


func _resize(n: int) -> void:
	sprites.resize(n)
	shadows.resize(n)
	_codes.resize(n)
	_keys.resize(n)
	_sorted.resize(n)


func _shadow(k: int, feet: Vector2, w: float, h: float, vel: Vector2, alpha: float) -> void:
	shadows.put(k, w, h, feet.x, feet.y - 1.0, vel.x, vel.y, 0, alpha, _shadow_uv)


func _write_unit(k: int, i: int) -> void:
	var u := _sim.units
	var p := u.pos[i]
	var feet := Vector2(p.x, p.y * Cfg.TILT)
	var variant := float(SpriteIds.unit_variant(u.utype[i], u.fac[i]))
	var seed := u.phase[i] / TAU
	var flags := FLAG_FLIP if u.face_left[i] == 1 else 0
	if u.alive[i] == UnitStore.DYING:
		var prog := 1.0 - u.dying[i] / DamageSystem.DEATH_TIME
		var alpha := clampf(u.dying[i] / 0.5, 0.0, 1.0)
		sprites.put(k, SCALE, SCALE, feet.x, feet.y, 0.0, 0.0, flags | FLAG_DEAD, alpha, Vector4(variant, prog, seed, 0.0))
		_shadow(k, feet, 20.0, 9.0, Vector2.ZERO, alpha)
		return
	var v := u.vel[i]
	var vs := Vector2(v.x, v.y * Cfg.TILT)
	var t := 0.0
	if v.length_squared() > 1.0:
		flags |= FLAG_MOVING
	if u.flash[i] > 0.0:
		flags |= FLAG_FLASH
	if u.atk_t[i] < _sim.db.attack_anim[u.utype[i]]:
		flags |= FLAG_ATTACK
		t = u.atk_t[i]
	sprites.put(k, SCALE, SCALE, feet.x, feet.y, vs.x, vs.y, flags, 1.0, Vector4(variant, t, seed, 0.0))
	_shadow(k, feet, 20.0, 9.0, vs, 1.0)


func _write_tree(k: int, t: int) -> void:
	var p := _sim.trees.pos[t]
	var feet := Vector2(p.x, p.y * Cfg.TILT)
	var id := float(SpriteIds.STATIC_OFFSET + SpriteIds.TREE_BASE + _sim.trees.variant[t])
	sprites.put(k, SCALE, SCALE, feet.x, feet.y, 0.0, 0.0, FLAG_SWAY, 1.0, Vector4(id, 0.0, 0.0, 0.0))
	_shadow(k, feet, 30.0, 12.0, Vector2.ZERO, 1.0)


func _write_house(k: int, h: int) -> void:
	var hs := _sim.houses
	var p := hs.pos[h]
	var feet := Vector2(p.x, p.y * Cfg.TILT)
	var id := float(SpriteIds.STATIC_OFFSET + SpriteIds.HOUSE_BASE + hs.fac[h])
	var flags := FLAG_FLASH if hs.flash[h] > 0.0 else 0
	sprites.put(k, SCALE, SCALE, feet.x, feet.y, 0.0, 0.0, flags, 1.0, Vector4(id, 0.0, 0.0, 0.0))
	_shadow(k, feet, 84.0, 28.0, Vector2.ZERO, 1.0)
