class_name MeteorFx
extends Node2D
## Візуал метеорита: маркер на землі, вогняний шлейф, падіння й вибух.

signal impact(wpos: Vector2)

const FALL_TIME := 0.85

var target_w := Vector2.ZERO
var _end := Vector2.ZERO
var _start := Vector2.ZERO
var _t := 0.0
var _trail: Array[Vector2] = []
var _light: PointLight2D


func launch(w: Vector2) -> void:
	target_w = w
	_end = Cfg.to_screen(w)
	_start = _end + Vector2(430.0, -1000.0)
	var m := CanvasItemMaterial.new()
	m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
	material = m
	_light = PointLight2D.new()
	_light.texture = MiscArt.light_texture()
	_light.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	_light.color = Color(1.0, 0.6, 0.25)
	_light.texture_scale = 3.0
	_light.energy = 1.4
	add_child(_light)


func _cur() -> Vector2:
	var u := clampf(_t / FALL_TIME, 0.0, 1.0)
	return _start.lerp(_end, pow(u, 1.7))


func _process(dt: float) -> void:
	_t += dt
	var c := _cur()
	_light.position = c
	_trail.append(c)
	if _trail.size() > 22:
		_trail.pop_front()
	queue_redraw()
	if _t >= FALL_TIME:
		impact.emit(target_w)
		queue_free()


func _draw() -> void:
	var u := clampf(_t / FALL_TIME, 0.0, 1.0)
	# маркер на землі
	var pr := 120.0 * (1.2 - 0.5 * u)
	var pts := PackedVector2Array()
	for i in 33:
		var a := TAU * i / 32.0
		pts.append(_end + Vector2(cos(a) * pr, sin(a) * pr * Cfg.TILT))
	var pulse := 0.5 + 0.5 * sin(_t * 18.0)
	draw_polyline(pts, Color(1.0, 0.25, 0.1, 0.35 + 0.4 * pulse), 2.0)
	# шлейф
	for i in _trail.size():
		var f := float(i) / maxf(1.0, _trail.size() - 1.0)
		draw_circle(_trail[i], 3.0 + 14.0 * f, Color(1.0, 0.45, 0.1, 0.10 + 0.22 * f))
	# куля вогню
	var c := _cur()
	draw_circle(c, 22.0, Color(1.0, 0.4, 0.08, 0.30))
	draw_circle(c, 14.0, Color(1.0, 0.6, 0.15, 0.6))
	draw_circle(c, 8.0, Color(1.0, 0.85, 0.5, 0.9))
	draw_circle(c, 4.0, Color(1.0, 1.0, 0.95, 1.0))
