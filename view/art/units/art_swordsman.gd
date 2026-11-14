class_name ArtSwordsman
extends RefCounted
## Спрайти частин тіла мечника.
## Порядок: [рука-зад, нога-зад, нога-перед, торс, голова, рука-перед, зброя, ефект (змах)].
## Літери: див. PixelUtil.unit_palette.

const ARM_B := ["dd", "dd", "dd", "dd", "ff", "ff"]
const ARM_F := ["lc", "lc", "lc", "lc", "ff", "ff"]
const LEG_B := ["pp", "pp", "pp", "pp", "kk", "kk"]
const LEG_F := ["qq", "qq", "qq", "qq", "kk", "kk"]
const TORSO := ["lccccd", "lccccd", "lccccd", "lccccd", "kkkkkk", "dcccdd"]
const HEAD := [".hhhh.", "hhhhhh", "hhhfkf", ".hhfff", "..kfff", "...kk."]
const SWORD := [".s.", ".s.", ".s.", ".s.", ".s.", ".s.", ".s.", ".s.", "ggg", ".w.", ".w."]


static func build(main: Color) -> Array[Image]:
	var pal := PixelUtil.unit_palette(main)
	var out: Array[Image] = []
	for rows in [ARM_B, LEG_B, LEG_F, TORSO, HEAD, ARM_F, SWORD]:
		out.append(PixelUtil.from_rows(rows, pal))
	out.append(_slash())
	return out


## Дуга змаху: світлий півмісяць, до кінця яскравіший.
static func _slash() -> Image:
	var img := Image.create(14, 14, false, Image.FORMAT_RGBA8)
	for step in 40:
		var ang := lerpf(-1.25, 1.25, step / 39.0)
		var x := int(round(cos(ang) * 11.0 - 1.0))
		var y := int(round(7.0 + sin(ang) * 6.5))
		var bright := 0.45 + 0.55 * (step / 39.0)
		for th in 2:
			var xx := x - th
			if xx >= 0 and xx < 14 and y >= 0 and y < 14:
				img.set_pixel(xx, y, Color(1.0, 0.97, 0.88, bright))
	return img
