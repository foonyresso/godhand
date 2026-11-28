class_name TreePlanter
extends RefCounted
## Розсаджує невеликий ліс і кілька самотніх дерев на суші.

var tree_pos := PackedVector2Array()
var tree_variant := PackedByteArray()
var _land := PackedByteArray()


func plant(land: PackedByteArray, island_center: Vector2, forest_center: Vector2, seed_value: int) -> void:
	_land = land
	var rng := RandomNumberGenerator.new()
	rng.seed = seed_value
	var pts: Array[Vector2] = []
	# невеликий ліс
	var tries := 0
	while pts.size() < 120 and tries < 3000:
		tries += 1
		var a := rng.randf() * TAU
		var rad := sqrt(rng.randf())
		var p := forest_center + Vector2(cos(a) * 380.0, sin(a) * 300.0) * rad
		if _safe(p) and _far_enough(pts, p, 34.0):
			pts.append(p)
	# кілька самотніх дерев
	tries = 0
	var lone := 0
	while lone < 30 and tries < 2000:
		tries += 1
		var p := island_center + Vector2(rng.randf_range(-950.0, 950.0), rng.randf_range(-700.0, 700.0))
		if p.distance_to(forest_center) > 450.0 and p.distance_to(island_center) > 160.0 \
				and _safe(p) and _far_enough(pts, p, 80.0):
			pts.append(p)
			lone += 1
	tree_pos = PackedVector2Array(pts)
	tree_variant.resize(pts.size())
	for i in pts.size():
		tree_variant[i] = rng.randi() % 3


func _is_land(p: Vector2) -> bool:
	var tx := int(p.x / Cfg.PX)
	var ty := int(p.y / Cfg.PX)
	if tx < 0 or ty < 0 or tx >= Cfg.MAP_W or ty >= Cfg.MAP_H:
		return false
	return _land[ty * Cfg.MAP_W + tx] == 1


func _safe(p: Vector2) -> bool:
	return _is_land(p) and _is_land(p + Vector2(24, 0)) and _is_land(p - Vector2(24, 0)) \
		and _is_land(p + Vector2(0, 24)) and _is_land(p - Vector2(0, 24))


func _far_enough(pts: Array[Vector2], p: Vector2, d: float) -> bool:
	var d2 := d * d
	for q in pts:
		if q.distance_squared_to(p) < d2:
			return false
	return true
