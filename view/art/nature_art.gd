class_name NatureArt
extends RefCounted
## Спрайти природи.


static func pine(variant: int) -> Image:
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
	PixelUtil.rect(img, cx - 1, crown, 2, 4, Color("2a1d16"))
	return img
