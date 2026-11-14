class_name Crater
extends Node2D
## Обпалений кратер на землі: повільно зникає.

var r := 80.0

func _draw() -> void:
	draw_colored_polygon(_ellipse(r * 1.0), Color(0.04, 0.03, 0.03, 0.55))
	draw_colored_polygon(_ellipse(r * 0.66), Color(0.02, 0.015, 0.015, 0.8))
	draw_polyline(_ellipse(r * 0.78), Color(0.9, 0.35, 0.1, 0.35), 2.0)

func _ellipse(rr: float) -> PackedVector2Array:
	var pts := PackedVector2Array()
	for i in 28:
		var a := TAU * i / 28.0
		pts.append(Vector2(cos(a) * rr, sin(a) * rr * Cfg.TILT))
	return pts

func fade() -> void:
	var tw := create_tween()
	tw.tween_interval(20.0)
	tw.tween_property(self, "modulate:a", 0.0, 30.0)
	tw.tween_callback(queue_free)
