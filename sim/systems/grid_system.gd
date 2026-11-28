class_name GridSystem
extends RefCounted
## Просторові сітки живих юнітів (по одній на фракцію) + пошук найближчого ворога.

var grids: Array[SpatialGrid] = []
var best_d2 := 0.0          # результат останнього nearest_enemy()
var _units: UnitStore
var _flat := PackedInt32Array()
var _n: Array[int] = []


func _init(units: UnitStore, world_size: Vector2, cell: float) -> void:
	_units = units
	for f in Cfg.FACTION_COUNT:
		var g := SpatialGrid.new()
		g.setup(world_size, cell)
		grids.append(g)
		_n.append(0)


func rebuild() -> void:
	var u := _units
	if _flat.size() < Cfg.FACTION_COUNT * u.cap:
		_flat.resize(Cfg.FACTION_COUNT * u.cap)
	for f in Cfg.FACTION_COUNT:
		_n[f] = 0
	for i in u.hi:
		if u.alive[i] == UnitStore.ALIVE:
			var f := u.fac[i]
			_flat[f * u.cap + _n[f]] = i
			_n[f] += 1
	for f in Cfg.FACTION_COUNT:
		grids[f].rebuild(u.pos, _flat, f * u.cap, _n[f])


## Найближчий юніт будь-якої ворожої фракції. Повертає слот або -1.
func nearest_enemy(faction: int, p: Vector2, radius: float) -> int:
	var best := -1
	var bd := INF
	for ef in Cfg.FACTION_COUNT:
		if ef == faction:
			continue
		var g := grids[ef]
		var id := g.nearest(p, radius, _units.pos)
		if id != -1 and g.best_d2 < bd:
			bd = g.best_d2
			best = id
	best_d2 = bd
	return best
