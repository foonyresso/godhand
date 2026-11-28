class_name ArtArcher
extends RefCounted
## Спрайти частин тіла лучника.
## Порядок: [рука-зад, нога-зад, нога-перед, торс, голова, рука-перед, зброя (лук), ефект (стріла на тятиві)].

const ARM_B := ["dd", "dd", "dd", "dd", "ff", "ff"]
const ARM_F := ["lc", "lc", "lc", "lc", "ff", "ff"]
const LEG_B := ["pp", "pp", "pp", "pp", "kk", "kk"]
const LEG_F := ["qq", "qq", "qq", "qq", "kk", "kk"]
const TORSO := ["lcctcd", "lcctcd", "lctccd", "ltcccd", "kkkkkk", "dcccdd"]
const HEAD := [".dddd.", "ddddld", "dddfkf", ".ddfff", "..kfff", "...kk."]
const BOW := ["t.w.", "t.ww", "tw.w", "tw.w", "t..w", "t..w", "t..w", "t..w", "t..w", "t..w", "t..w", "tw.w", "t.ww", "t.w."]
const NOCK := ["ttttttttss"]


static func build(main: Color) -> Array[Image]:
	var pal := PixelUtil.unit_palette(main)
	var out: Array[Image] = []
	for rows in [ARM_B, LEG_B, LEG_F, TORSO, HEAD, ARM_F, BOW, NOCK]:
		out.append(PixelUtil.from_rows(rows, pal))
	return out
