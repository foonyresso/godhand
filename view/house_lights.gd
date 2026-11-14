class_name HouseLights
extends Node2D
## Тепле світло з вікон будинків (PointLight2D на дім, їх мало).

var _sim: SimWorld
var _tex: ImageTexture
var _lights: Dictionary = {}     # id дому -> PointLight2D


func setup(ctx: GameContext) -> void:
	_sim = ctx.sim
	_tex = MiscArt.light_texture()


## Раз на тік: створити/прибрати світло за станом будинків.
func sync() -> void:
	var hs := _sim.houses
	if hs.size() == 0 and not _lights.is_empty():
		clear()
	for h in hs.size():
		var alive := hs.alive[h]
		if alive and not _lights.has(h):
			_lights[h] = _make_light(hs.pos[h])
		elif not alive and _lights.has(h):
			(_lights[h] as PointLight2D).queue_free()
			_lights.erase(h)


func clear() -> void:
	for h in _lights:
		(_lights[h] as PointLight2D).queue_free()
	_lights.clear()


func _process(_dt: float) -> void:
	var t := Time.get_ticks_msec() * 0.001
	for h in _lights:
		(_lights[h] as PointLight2D).energy = 0.85 + sin(t * 6.0 + h * 1.7) * 0.06 + sin(t * 13.0 + h) * 0.04


func _make_light(p: Vector2) -> PointLight2D:
	var l := PointLight2D.new()
	l.texture = _tex
	l.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	l.texture_scale = 1.3
	l.energy = 0.85
	l.color = Color(1.0, 0.74, 0.45)
	l.position = Vector2(p.x, p.y * Cfg.TILT - 6.0)
	add_child(l)
	return l
