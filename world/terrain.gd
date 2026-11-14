class_name Terrain
extends RefCounted
## Генерація острова: рельєф (картинка), карта прохідності й позиції дерев.
## Усе навколо острова — вода.

var image: Image
var land := PackedByteArray()          # 1 = суша
var island_center := Vector2.ZERO      # світові координати
var forest_center := Vector2.ZERO
var tree_pos := PackedVector2Array()
var tree_variant := PackedByteArray()


func generate(seed_value: int = 7) -> void:
	var W := Cfg.MAP_W
	var H := Cfg.MAP_H
	var shape := FastNoiseLite.new()
	shape.seed = seed_value
	shape.frequency = 0.0045
	shape.fractal_octaves = 4
	var patch := FastNoiseLite.new()
	patch.seed = seed_value + 5
	patch.frequency = 0.02
	patch.fractal_octaves = 2

	island_center = Cfg.WORLD_SIZE * 0.5
	forest_center = island_center + Vector2(520.0, 140.0)
	var fc := forest_center / Cfg.PX
	var cx := W * 0.5
	var cy := H * 0.5
	var rx := W * 0.40
	var ry := H * 0.40

	land.resize(W * H)
	var data := PackedByteArray()
	data.resize(W * H * 4)

	for y in H:
		var dy := (y - cy) / ry
		for x in W:
			var dx := (x - cx) / rx
			var d := sqrt(dx * dx + dy * dy)
			var v := 1.0 - pow(d, 1.8) + shape.get_noise_2d(x, y) * 0.5
			var i := y * W + x
			var o := i * 4
			var grain := ((x * 73856093) ^ (y * 19349663)) & 7
			var r := 0
			var g := 0
			var b := 0
			var a := 255
			if v < 0.30:
				# вода: чим далі від берега, тим темніше. Альфа 128 = ознака води для шейдера
				var t := clampf(v / 0.30, 0.0, 1.0)
				t = t * t
				r = int(lerpf(13.0, 34.0, t)) + (grain >> 2)
				g = int(lerpf(27.0, 78.0, t)) + (grain >> 2)
				b = int(lerpf(46.0, 104.0, t)) + (grain >> 1)
				if v > 0.275 and ((x + y) & 1) == 0:   # піна біля берега
					r = 120
					g = 160
					b = 168
				a = 128
				land[i] = 0
			elif v < 0.37:
				r = 138 + grain * 2
				g = 120 + grain * 2
				b = 82 + grain
				land[i] = 1 if v > 0.31 else 0
			else:
				var pn := patch.get_noise_2d(x, y)
				var fd := Vector2((x - fc.x) / 95.0, (y - fc.y) / 80.0).length()
				var forest := clampf(1.3 - fd, 0.0, 1.0)
				r = int(lerpf(44.0, 30.0, forest)) + int(pn * 10.0) + grain
				g = int(lerpf(74.0, 52.0, forest)) + int(pn * 14.0) + grain
				b = int(lerpf(52.0, 40.0, forest)) + int(pn * 8.0) + (grain >> 1)
				land[i] = 1
			data[o] = clampi(r, 0, 255)
			data[o + 1] = clampi(g, 0, 255)
			data[o + 2] = clampi(b, 0, 255)
			data[o + 3] = a
	image = Image.create_from_data(W, H, false, Image.FORMAT_RGBA8, data)
	_plant_trees(seed_value)


func _is_land(p: Vector2) -> bool:
	var tx := int(p.x / Cfg.PX)
	var ty := int(p.y / Cfg.PX)
	if tx < 0 or ty < 0 or tx >= Cfg.MAP_W or ty >= Cfg.MAP_H:
		return false
	return land[ty * Cfg.MAP_W + tx] == 1


func _safe(p: Vector2) -> bool:
	return _is_land(p) and _is_land(p + Vector2(24, 0)) and _is_land(p - Vector2(24, 0)) \
		and _is_land(p + Vector2(0, 24)) and _is_land(p - Vector2(0, 24))


func _plant_trees(seed_value: int) -> void:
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


func _far_enough(pts: Array[Vector2], p: Vector2, d: float) -> bool:
	var d2 := d * d
	for q in pts:
		if q.distance_squared_to(p) < d2:
			return false
	return true
