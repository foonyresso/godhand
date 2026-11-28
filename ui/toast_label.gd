class_name ToastLabel
extends Label
## Коротке повідомлення посередині зверху (за сигналом `toast_requested`).

var _t := 0.0


func setup(ctx: GameContext) -> void:
	add_theme_color_override("font_color", Color(1.0, 0.7, 0.6))
	add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.9))
	add_theme_constant_override("outline_size", 5)
	anchor_left = 0.5
	anchor_right = 0.5
	anchor_top = 0.0
	anchor_bottom = 0.0
	grow_horizontal = Control.GROW_DIRECTION_BOTH
	offset_left = 0
	offset_right = 0
	offset_top = 70
	offset_bottom = 70
	modulate.a = 0.0
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	ctx.bus.toast_requested.connect(show_text)


func show_text(msg: String) -> void:
	text = msg
	_t = 1.6
	modulate.a = 1.0


func _process(dt: float) -> void:
	if _t > 0.0:
		_t -= dt
		modulate.a = clampf(_t / 0.4, 0.0, 1.0)
