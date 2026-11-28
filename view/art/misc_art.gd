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
