class_name HouseSystem
extends RefCounted
## Будинки: постановка й спавн юнітів за таймером.

const MIN_DISTANCE := 110.0

var _h: HouseStore
var _trees: TreeStore
var _u: UnitStore
var _map: MapData
var _db: UnitDb
var _spawn: SpawnSystem
var _ev: SimEvents


func _init(houses: HouseStore, trees: TreeStore, units: UnitStore, map: MapData, db: UnitDb, spawn: SpawnSystem, events: SimEvents) -> void:
	_h = houses
	_trees = trees
	_u = units
	_map = map
	_db = db
	_spawn = spawn
	_ev = events


func can_place(p: Vector2) -> bool:
	for off in [Vector2.ZERO, Vector2(30, 0), Vector2(-30, 0), Vector2(0, 20), Vector2(0, -20)]:
		if not _map.is_land(p + off):
			return false
	for i in _h.size():
		if _h.alive[i] and p.distance_to(_h.pos[i]) < MIN_DISTANCE:
			return false
	return true


func place(f: int, p: Vector2) -> int:
	if not can_place(p):
		return -1
	for i in _trees.size():
		if _trees.alive[i] == 1 and _trees.pos[i].distance_to(p) < 42.0:
			_trees.alive[i] = 0
	return _h.add(f, p)


func update(dt: float) -> void:
	var h := _h
	for i in h.size():
		if not h.alive[i]:
			continue
		h.flash[i] -= dt
		h.timer[i] -= dt
		if h.timer[i] > 0.0:
			continue
		var f := h.fac[i]
		if _u.count[f] >= Cfg.MAX_UNITS_PER_FACTION:
			h.timer[i] = 0.5
			continue
		h.timer[i] = Cfg.SPAWN_INTERVAL
		var hp_pos := h.pos[i]
		for attempt in 6:
			var p := hp_pos + Vector2(randf_range(-26.0, 26.0), randf_range(16.0, 34.0))
			if _map.is_land(p):
				_spawn.spawn_unit(f, _db.pick_spawn_type(), p, hp_pos)
				_ev.push(SimEvents.Type.SPAWN, p.x, p.y, f)
				break
