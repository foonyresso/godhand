class_name SimWorld
extends RefCounted
## Фасад симуляції. Володіє даними (`sim/state/`) і правилами (`sim/systems/`),
## веде фіксований тік. Без вузлів і рендера: можна переписати на Rust.
##
## Читач (візуал) бере масиви з `units`, `houses`, `trees`, `projectiles`
## і забирає події з `events`. Писати в дані має лише симуляція.

var db: UnitDb
var map: MapData
var units := UnitStore.new()
var houses := HouseStore.new()
var trees := TreeStore.new()
var projectiles := ProjectileStore.new()
var events := SimEvents.new()
var tick_no := 0

var grid: GridSystem
var damage: DamageSystem
var spawner: SpawnSystem
var house_sys: HouseSystem
var blasts: BlastSystem
var colony: ColonySystem
var _proj_sys: ProjectileSystem
var _ai: UnitAi


func _init(p_db: UnitDb, p_map: MapData) -> void:
	db = p_db
	map = p_map
	grid = GridSystem.new(units, map.world_size, 64.0)
	damage = DamageSystem.new(units, houses, events)
	_proj_sys = ProjectileSystem.new(units, houses, projectiles, damage, events)
	var attack := AttackSystem.new(units, houses, db, damage, _proj_sys)
	var target := TargetingSystem.new(units, houses, db, grid)
	var move := MovementSystem.new(units, map, db)
	_ai = UnitAi.new(units, houses, db, move, target, attack)
	spawner = SpawnSystem.new(units, db, map)
	house_sys = HouseSystem.new(houses, trees, units, map, db, spawner, events)
	blasts = BlastSystem.new(units, houses, trees, damage, events)
	colony = ColonySystem.new(units, houses, db)


func tick(dt: float) -> void:
	tick_no += 1
	grid.rebuild()
	_ai.update_all(dt, tick_no)
	house_sys.update(dt)
	_proj_sys.update(dt)
	colony.update(dt)


# ------------------------------------------------------------ API для гравця й інструментів

func is_land(p: Vector2) -> bool:
	return map.is_land(p)


func can_place_house(p: Vector2) -> bool:
	return house_sys.can_place(p)


func place_house(faction: int, p: Vector2) -> int:
	return house_sys.place(faction, p)


func spawn_unit(faction: int, type_idx: int, p: Vector2, home_pos: Vector2) -> int:
	return spawner.spawn_unit(faction, type_idx, p, home_pos)


func spawn_crowd(faction: int, n: int, center: Vector2, spread: float) -> void:
	spawner.spawn_crowd(faction, n, center, spread)


func blast(w: Vector2, r: float) -> void:
	blasts.blast(w, r)


func clear_units_and_houses() -> void:
	units.clear()
	houses.clear()
	projectiles.clear()
	colony.reset()
