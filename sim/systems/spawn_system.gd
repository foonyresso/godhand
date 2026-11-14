class_name SpawnSystem
extends RefCounted
## Створення юнітів.

var _u: UnitStore
var _db: UnitDb
var _map: MapData


func _init(units: UnitStore, db: UnitDb, map: MapData) -> void:
	_u = units
	_db = db
	_map = map


func spawn_unit(f: int, type_idx: int, p: Vector2, home_pos: Vector2) -> int:
	var u := _u
	var i := u.alloc()
	u.alive[i] = UnitStore.ALIVE
	u.gen[i] += 1
	u.fac[i] = f
	u.utype[i] = type_idx
	u.pos[i] = p
	u.vel[i] = Vector2.ZERO
	u.kb[i] = Vector2.ZERO
	u.home[i] = home_pos
	u.goal[i] = p
	u.hp[i] = _db.max_hp[type_idx]
	u.cd[i] = randf() * 0.5
	u.flash[i] = 0.0
	u.dying[i] = 0.0
	u.wait[i] = randf() * 2.0
	u.phase[i] = randf() * TAU
	u.face_left[i] = 0
	u.atk_t[i] = 99.0
	u.atk_pend[i] = -1.0
	u.tgt_type[i] = UnitStore.T_NONE
	u.count[f] += 1
	return i


## Натовп для тесту продуктивності: n юнітів фракції f навколо точки.
func spawn_crowd(f: int, n: int, center: Vector2, spread: float) -> void:
	var made := 0
	var tries := 0
	while made < n and tries < n * 10:
		tries += 1
		var p := center + Vector2(randf_range(-spread, spread), randf_range(-spread, spread) * 0.75)
		if _map.is_land(p):
			spawn_unit(f, _db.pick_spawn_type(), p, center)
			made += 1
