class_name CursorView
extends Node2D
## Підказка під курсором: малює поточний інструмент (`GameTool.draw_cursor`).

var _ctx: GameContext


func setup(ctx: GameContext) -> void:
	_ctx = ctx
	z_index = 11


func _process(_dt: float) -> void:
	queue_redraw()


func _draw() -> void:
	if _ctx == null or _ctx.tools.current == null:
		return
	if get_viewport().gui_get_hovered_control() != null:
		return
	_ctx.tools.current.draw_cursor(self, _ctx, _ctx.mouse_world())
