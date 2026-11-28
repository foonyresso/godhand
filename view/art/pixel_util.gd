class_name PixelUtil
extends RefCounted
## Малювання піксель-арту з рядків і прямокутників.

## rows: масив рядків однакової довжини; літера -> колір з палітри, інші (".") прозорі.
static func from_rows(rows: Array, pal: Dictionary) -> Image:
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


static func rect(img: Image, x: int, y: int, w: int, h: int, c: Color) -> void:
	for yy in range(y, y + h):
		for xx in range(x, x + w):
			if xx >= 0 and yy >= 0 and xx < img.get_width() and yy < img.get_height():
				img.set_pixel(xx, yy, c)


## Стандартна палітра юніта: літери k f h s g w t p q + c/d/l від кольору фракції.
static func unit_palette(main: Color) -> Dictionary:
	return {
		"k": Color("15121d"), "f": Color("e0b080"), "h": Color("8c95a6"), "s": Color("dfe6f0"),
		"g": Color("c9a24a"), "w": Color("7a5532"), "t": Color("d8ccb0"),
		"p": Color("2b2733"), "q": Color("3a3542"),
		"c": main, "d": main.darkened(0.4), "l": main.lightened(0.25),
	}
