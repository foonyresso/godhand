class_name BuildingArt
extends RefCounted
## Спрайти будівель.


static func house(c: Color) -> Image:
	var img := Image.create(32, 30, false, Image.FORMAT_RGBA8)
	var wall1 := Color("40384a")
	var wall2 := Color("352e3f")
	var dark := Color("15121d")
	var glow := Color("f2b45a")
	var cd := c.darkened(0.4)
	var cl := c.lightened(0.2)
	PixelUtil.rect(img, 22, 3, 4, 9, dark)                       # димар
	PixelUtil.rect(img, 4, 15, 24, 13, wall1)                    # стіни
	for y in range(15, 28, 2):
		PixelUtil.rect(img, 4, y, 24, 1, wall2)
	PixelUtil.rect(img, 3, 28, 26, 2, dark)                      # фундамент
	for y in range(2, 16):                              # дах
		var half := int(round((y - 2) * 15.0 / 13.0))
		for x in range(16 - half, 16 + half + 1):
			var col := cl if x < 16 else cd
			if x == 16:
				col = c
			if y % 3 == 2:
				col = col.darkened(0.25)
			img.set_pixel(x, y, col)
	PixelUtil.rect(img, 1, 16, 30, 1, dark.lerp(wall2, 0.3))     # тінь під дахом
	PixelUtil.rect(img, 13, 21, 6, 7, dark)                      # двері
	PixelUtil.rect(img, 14, 22, 4, 6, glow)
	PixelUtil.rect(img, 6, 19, 4, 4, dark)                       # вікна
	PixelUtil.rect(img, 7, 20, 2, 2, glow)
	PixelUtil.rect(img, 22, 19, 4, 4, dark)
	PixelUtil.rect(img, 23, 20, 2, 2, glow)
	PixelUtil.rect(img, 16, 0, 1, 3, dark)                       # прапорець
	PixelUtil.rect(img, 17, 0, 4, 2, cl)
	return img
