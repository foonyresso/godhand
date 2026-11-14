class_name PixelArt
extends RefCounted
## Процедурний піксель-арт: силуети в дусі "Two Crowns". Все малюється кодом,
## тому в репо немає бінарних ассетів. Усі спрайти пакуються в один атлас,
## щоб малювати їх одним батчем (MultiMesh).

const SWORD_ROWS := [
	"....hhh.....",
	"...hhhhh....",
	"...hhhkf..s.",
	"....fff...s.",
	"...lcccc..s.",
	"..dlccccc.s.",
	"..dcccccc.s.",
	"..dccccccggg",
	"..dcccccc.f.",
	"...kcccck...",
	"...kkkkkk...",
	"...kk..kk...",
	"...kk..kk...",
	"..kkk..kkk..",
]

const ARCHER_ROWS := [
	"....ddd..w..",
	"...ddddd.tw.",
	"...ddfkd.tw.",
	"....fff..tw.",
	"...lcccc.tw.",
	"..dlccccffw.",
	"..dccccc.tw.",
	"..dccccc.tw.",
	"..dccccc.tw.",
	"...kccck.tw.",
	"...kkkkk..w.",
	"...kk.kk....",
	"...kk.kk....",
	"..kkk.kkk...",
]

static var _atlas: AtlasData = null


class AtlasData:
	var texture: ImageTexture
	var size := Vector2.ZERO
	var rects := {}   # имʼя -> Rect2i

	func uv(name: String) -> Vector4:
		var r: Rect2i = rects[name]
		return Vector4(r.position.x / size.x, r.position.y / size.y, r.size.x / size.x, r.size.y / size.y)


static func atlas() -> AtlasData:
	if _atlas != null:
		return _atlas
	var a := AtlasData.new()
	a.size = Vector2(256, 64)
	var img := Image.create(256, 64, false, Image.FORMAT_RGBA8)
	var cur := [1]   # лямбда копіює прості змінні, тому лічильник у масиві
	var put := func(name: String, sprite: Image) -> void:
		img.blit_rect(sprite, Rect2i(Vector2i.ZERO, sprite.get_size()), Vector2i(cur[0], 1))
		a.rects[name] = Rect2i(cur[0], 1, sprite.get_width(), sprite.get_height())
		cur[0] += sprite.get_width() + 2
	for f in 2:
		for k in 2:
			put.call("u_%d_%d" % [k, f], _unit(k, f))
	for f in 2:
		put.call("h_%d" % f, _house(f))
	for v in 3:
		put.call("t_%d" % v, _pine(v))
	put.call("shadow", _shadow())
	put.call("arrow", _arrow())
	a.texture = ImageTexture.create_from_image(img)
	_atlas = a
	return a


static func _unit(k: int, f: int) -> Image:
	var rows: Array = SWORD_ROWS if k == 0 else ARCHER_ROWS
	var main := Cfg.faction_color(f)
	var pal := {
		"k": Color("15121d"), "f": Color("e0b080"), "h": Color("8c95a6"), "s": Color("dfe6f0"),
		"g": Color("c9a24a"), "w": Color("7a5532"), "t": Color("d8ccb0"),
		"c": main, "d": main.darkened(0.4), "l": main.lightened(0.25),
	}
	var w: int = (rows[0] as String).length()
	var h := rows.size()
	var img := Image.create(w, h, false, Image.FORMAT_RGBA8)
	for y in h:
		var row: String = rows[y]
		for x in w:
			var ch := row[x]
			if pal.has(ch):
				img.set_pixel(x, y, pal[ch])
	return img


static func _rect(img: Image, x: int, y: int, w: int, h: int, c: Color) -> void:
	for yy in range(y, y + h):
		for xx in range(x, x + w):
			if xx >= 0 and yy >= 0 and xx < img.get_width() and yy < img.get_height():
				img.set_pixel(xx, yy, c)


static func _house(f: int) -> Image:
	var img := Image.create(32, 30, false, Image.FORMAT_RGBA8)
	var wall1 := Color("40384a")
	var wall2 := Color("352e3f")
	var dark := Color("15121d")
	var glow := Color("f2b45a")
	var c := Cfg.faction_color(f)
	var cd := c.darkened(0.4)
	var cl := c.lightened(0.2)
	_rect(img, 22, 3, 4, 9, dark)                       # димар
	_rect(img, 4, 15, 24, 13, wall1)                    # стіни
	for y in range(15, 28, 2):
		_rect(img, 4, y, 24, 1, wall2)
	_rect(img, 3, 28, 26, 2, dark)                      # фундамент
	for y in range(2, 16):                              # дах
		var half := int(round((y - 2) * 15.0 / 13.0))
		for x in range(16 - half, 16 + half + 1):
			var col := cl if x < 16 else cd
			if x == 16:
				col = c
			if y % 3 == 2:
				col = col.darkened(0.25)
			img.set_pixel(x, y, col)
	_rect(img, 1, 16, 30, 1, dark.lerp(wall2, 0.3))     # тінь під дахом
	_rect(img, 13, 21, 6, 7, dark)                      # двері
	_rect(img, 14, 22, 4, 6, glow)
	_rect(img, 6, 19, 4, 4, dark)                       # вікна
	_rect(img, 7, 20, 2, 2, glow)
	_rect(img, 22, 19, 4, 4, dark)
	_rect(img, 23, 20, 2, 2, glow)
	_rect(img, 16, 0, 1, 3, dark)                       # прапорець
	_rect(img, 17, 0, 4, 2, cl)
	return img


static func _pine(variant: int) -> Image:
	var w := 16
	var h := 24 + variant * 4
	var img := Image.create(w, h, false, Image.FORMAT_RGBA8)
	var dark := Color("10201a")
	var mid := Color("1b382e")
	var light := Color("2b5a44")
	var crown := h - 4
	var cx := 8
	for y in crown:
		var tier := y / 7
		var local := y % 7
		var half := mini(1 + tier * 2 + int(local * 0.5), 7)
		for x in range(cx - half, cx + half):
			var col := mid
			if x < cx - half * 0.4 and local > 0:
				col = light
			elif x >= cx + half * 0.3:
				col = dark
			if local >= 5:
				col = col.darkened(0.25)
			img.set_pixel(x, y, col)
	_rect(img, cx - 1, crown, 2, 4, Color("2a1d16"))
	return img


static func _shadow() -> Image:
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


static func _arrow() -> Image:
	var img := Image.create(8, 3, false, Image.FORMAT_RGBA8)
	_rect(img, 0, 1, 7, 1, Color("e8dcc0"))
	_rect(img, 6, 0, 2, 3, Color("cfd8e3"))
	_rect(img, 0, 0, 1, 3, Color("a89870"))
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
