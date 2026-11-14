class_name CursorView
extends Node2D
## Привид будинку або коло метеорита під курсором.

var game


func _process(_dt: float) -> void:
	queue_redraw()


func _draw() -> void:
	if game == null or game.pointer_over_ui():
		return
	var w: Vector2 = game.mouse_world()
	var s := Cfg.to_screen(w)
	if game.tool < 2:
		var ok: bool = game.sim.can_place_house(w)
		var a := PixelArt.atlas()
		var r: Rect2i = a.rects["h_%d" % game.tool]
		var col := Color(1, 1, 1, 0.65) if ok else Color(1.0, 0.3, 0.3, 0.55)
		var sz := Vector2(r.size) * 2.0
		draw_texture_rect_region(a.texture, Rect2(s + Vector2(-sz.x * 0.5, -sz.y), sz), Rect2(r), col)
	else:
		var pts := PackedVector2Array()
		for i in 49:
			var ang := TAU * i / 48.0
			pts.append(s + Vector2(cos(ang), sin(ang) * Cfg.TILT) * Cfg.METEOR_RADIUS)
		draw_polyline(pts, Color(1.0, 0.45, 0.15, 0.8), 2.0)
		draw_line(s + Vector2(-8, 0), s + Vector2(8, 0), Color(1, 0.6, 0.3, 0.9), 2.0)
		draw_line(s + Vector2(0, -8), s + Vector2(0, 8), Color(1, 0.6, 0.3, 0.9), 2.0)
