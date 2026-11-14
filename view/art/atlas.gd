class_name Atlas
extends RefCounted
## Єдиний атлас усіх спрайтів (юніти по частинах, дерева, будинки, тінь, стріла).
## Один атлас = один виклик малювання на весь світ.

const WIDTH := 256
const HEIGHT := 128

var texture: ImageTexture
var size := Vector2(WIDTH, HEIGHT)
var rects := {}                # ім'я -> Rect2i

var _db: UnitDb
var _img: Image
var _cx := 1
var _cy := 1
var _row_h := 0


func _init(db: UnitDb) -> void:
	_db = db
	_img = Image.create(WIDTH, HEIGHT, false, Image.FORMAT_RGBA8)
	for t in db.size():
		var art: Script = ContentRegistry.unit_art(db.types[t].art_id)
		for f in Cfg.FACTION_COUNT:
			var parts: Array[Image] = art.build(Cfg.faction_color(f))
			var v := SpriteIds.unit_variant(t, f)
			for i in parts.size():
				_put("p_%d_%d" % [v, i], parts[i])
	for f in Cfg.FACTION_COUNT:
		_put("h_%d" % f, BuildingArt.house(Cfg.faction_color(f)))
	for v in 3:
		_put("t_%d" % v, NatureArt.pine(v))
	_put("shadow", MiscArt.shadow())
	_put("arrow", MiscArt.arrow())
	texture = ImageTexture.create_from_image(_img)


func uv(name: String) -> Vector4:
	var r: Rect2i = rects[name]
	return Vector4(r.position.x / size.x, r.position.y / size.y, r.size.x / size.x, r.size.y / size.y)


func rect(name: String) -> Rect2i:
	return rects[name]


## Для шейдера: UV усіх частин тіла, індекс = варіант*8 + частина.
func part_uv_array() -> Array[Vector4]:
	var out: Array[Vector4] = []
	out.resize(SpriteIds.MAX_VARIANTS * SpriteIds.PARTS)
	out.fill(Vector4())
	for t in _db.size():
		for f in Cfg.FACTION_COUNT:
			var v := SpriteIds.unit_variant(t, f)
			for i in SpriteIds.PARTS:
				out[v * SpriteIds.PARTS + i] = uv("p_%d_%d" % [v, i])
	return out


## Для шейдера: UV статичних спрайтів (дерева, потім будинки).
func static_uv_array() -> Array[Vector4]:
	var out: Array[Vector4] = []
	out.resize(SpriteIds.MAX_STATIC)
	out.fill(Vector4())
	for v in 3:
		out[SpriteIds.TREE_BASE + v] = uv("t_%d" % v)
	for f in Cfg.FACTION_COUNT:
		out[SpriteIds.HOUSE_BASE + f] = uv("h_%d" % f)
	return out


## Для шейдера: який риг анімації (0 ближній, 1 лук) у кожного варіанта.
func variant_anim_array() -> Array[float]:
	var out: Array[float] = []
	out.resize(SpriteIds.MAX_VARIANTS)
	out.fill(0.0)
	for t in _db.size():
		for f in Cfg.FACTION_COUNT:
			out[SpriteIds.unit_variant(t, f)] = float(_db.types[t].anim_set)
	return out


func _put(name: String, sprite: Image) -> void:
	var w := sprite.get_width()
	var h := sprite.get_height()
	if _cx + w + 1 > WIDTH:
		_cx = 1
		_cy += _row_h + 2
		_row_h = 0
	_img.blit_rect(sprite, Rect2i(Vector2i.ZERO, sprite.get_size()), Vector2i(_cx, _cy))
	rects[name] = Rect2i(_cx, _cy, w, h)
	_cx += w + 2
	_row_h = maxi(_row_h, h)
