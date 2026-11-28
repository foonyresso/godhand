class_name ScreenFlash
extends CanvasLayer
## Короткий білий спалах на весь екран (за сигналом `flash_requested`).

var _rect: ColorRect


func setup(ctx: GameContext) -> void:
	layer = 3
	_rect = ColorRect.new()
	_rect.set_anchors_preset(Control.PRESET_FULL_RECT)
	_rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_rect.color = Color(1, 0.9, 0.75, 0.0)
	add_child(_rect)
	ctx.bus.flash_requested.connect(_flash)


func _flash(alpha: float) -> void:
	_rect.color.a = alpha
	create_tween().tween_property(_rect, "color:a", 0.0, 0.3)
