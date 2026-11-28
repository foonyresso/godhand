class_name TerrainGen
extends RefCounted
## Рельєф острова з шуму: картинка (альфа 128 = вода) та карта прохідності.
## Усе навколо острова — вода.

var image: Image
var land := PackedByteArray()
var island_center := Vector2.ZERO      # світові координати
var forest_center := Vector2.ZERO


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
