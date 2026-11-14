class_name TargetingSystem
extends RefCounted
## Вибір цілі: найближчий ворог у полі зору, інакше найближчий ворожий дім.

var _u: UnitStore
var _h: HouseStore
var _db: UnitDb
var _grid: GridSystem


func _init(units: UnitStore, houses: HouseStore, db: UnitDb, grid: GridSystem) -> void:
	_u = units
	_h = houses
	_db = db
	_grid = grid


func retarget(i: int) -> void:
	var u := _u
	var p := u.pos[i]
	var best := _grid.nearest_enemy(u.fac[i], p, _db.sight[u.utype[i]])
	if best != -1:
		u.tgt_type[i] = UnitStore.T_UNIT
		u.tgt_id[i] = best
		u.tgt_gen[i] = u.gen[best]
		return
	var bh := -1
	var hd := INF
	var f := u.fac[i]
	for h in _h.size():
		if _h.alive[h] and _h.fac[h] != f:
			var d := p.distance_squared_to(_h.pos[h])
			if d < hd:
				hd = d
				bh = h
	if bh != -1:
		u.tgt_type[i] = UnitStore.T_HOUSE
		u.tgt_id[i] = bh
	else:
		u.tgt_type[i] = UnitStore.T_NONE
