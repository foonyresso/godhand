class_name MiscArt
extends RefCounted
## Дрібні спільні спрайти: тінь, стріла, текстура світла.


static func shadow() -> Image:
	var w := 32
	var h := 16
	var img := Image.create(w, h, false, Image.FORMAT_RGBA8)
	for y in h:
		for x in w:
			var nx := (x + 0.5 - w * 0.5) / (w * 0.5)
			var ny := (y + 0.5 - h * 0.5) / (h * 0.5)
			var d := sqrt(nx * nx + ny * ny)
			var a := clampf(1.0 - d, 0.0, 1.0)
			img.set_pixel(x, y, Color(0, 0, 0, minf(a * 1.4, 0.55)))
	return img


static func arrow() -> Image:
	var img := Image.create(14, 3, false, Image.FORMAT_RGBA8)
	for x in 5:                                       # слід за стрілою
		img.set_pixel(x, 1, Color(1.0, 0.9, 0.7, 0.10 + 0.08 * x))
	PixelUtil.rect(img, 5, 1, 7, 1, Color("e8dcc0"))           # древко
	PixelUtil.rect(img, 11, 0, 3, 3, Color("cfd8e3"))          # наконечник
	img.set_pixel(13, 1, Color("ffffff"))
	PixelUtil.rect(img, 5, 0, 1, 3, Color("a89870"))           # оперення
	return img


## Радіальна текстура для світла (білий центр -> чорний край).
static func light_texture() -> ImageTexture:
	var n := 128
	var img := Image.create(n, n, false, Image.FORMAT_RGBA8)
	for y in n:
		for x in n:
			var nx := (x + 0.5 - n * 0.5) / (n * 0.5)
			var ny := (y + 0.5 - n * 0.5) / (n * 0.5)
			var d := clampf(sqrt(nx * nx + ny * ny), 0.0, 1.0)
			var v := pow(1.0 - d, 2.0)
			img.set_pixel(x, y, Color(v, v, v, 1.0))
	return ImageTexture.create_from_image(img)


static var _debris_cache := {}


## Текстура уламка: 0 — обгоріла дошка, 1 — шмат металу, 2 — обвуглена грудка.
static func debris(kind: int) -> ImageTexture:
	if _debris_cache.has(kind):
		return _debris_cache[kind]
	var rng := RandomNumberGenerator.new()
	rng.seed = 7001 + kind
	var poly: PackedVector2Array
	var w := 10
	var h := 6
	match kind:
		0:  # дошка: видовжена, рвані краї
			poly = PackedVector2Array([Vector2(0.5, 1.5), Vector2(3, 0.5), Vector2(6, 1), Vector2(9.5, 0.5), Vector2(8.5, 3), Vector2(9.5, 5), Vector2(5, 4.5), Vector2(2, 5.5), Vector2(1, 3.5)])
		1:  # метал: гострий кутастий осколок
			w = 8
			h = 7
			poly = PackedVector2Array([Vector2(0.5, 5.5), Vector2(2, 1.5), Vector2(7.5, 0.5), Vector2(5, 3), Vector2(6.5, 6.5), Vector2(3, 5)])
		_:  # грудка землі й вугілля
			w = 7
			h = 6
			poly = PackedVector2Array([Vector2(1, 1.5), Vector2(3.5, 0.5), Vector2(6, 1.5), Vector2(6.5, 4), Vector2(4, 5.5), Vector2(1.5, 4.5)])
	var img := Image.create(w, h, false, Image.FORMAT_RGBA8)
	for y in h:
		for x in w:
			var c := Vector2(x + 0.5, y + 0.5)
			if not Geometry2D.is_point_in_polygon(c, poly):
				continue
			var n := rng.randf()
			var col: Color
			match kind:
				0:
					col = Color("6b4426") if (y + x / 3) % 2 == 0 else Color("4f321b")
					if x >= w - 3 or n < 0.15:
						col = Color("1c1410")          # обгорілий кінець
				1:
					col = Color("8a919c") if n > 0.4 else Color("5d636e")
					if y <= 1:
						col = Color("c8cfd8")          # блиск краю
					if n < 0.12:
						col = Color("2a2623")          # кіптява
				_:
					col = Color("2b221c") if n > 0.3 else Color("15110e")
					if n > 0.9:
						col = Color("c4531a")          # жарина
			img.set_pixel(x, y, col)
	var t := ImageTexture.create_from_image(img)
	_debris_cache[kind] = t
	return t
