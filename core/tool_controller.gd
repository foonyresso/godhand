class_name ToolController
extends Node
## Поточний інструмент: вибір, клік по карті, гарячі клавіші.
## Нічого не знає про конкретні інструменти (вони з `ContentRegistry.make_tools()`).

signal selected(tool: GameTool)

var tools: Array[GameTool] = []
var current: GameTool
var _ctx: GameContext


func setup(ctx: GameContext) -> void:
	_ctx = ctx
	tools = ContentRegistry.make_tools()
	for t in tools:
		if not t.instant:
			select(t)
			break


## Вибрати інструмент (для instant — одразу виконати).
func select(t: GameTool) -> void:
	if t.instant:
		t.use(_ctx, Vector2.ZERO)
		return
	current = t
	selected.emit(t)


func _unhandled_input(ev: InputEvent) -> void:
	if _ctx == null:
		return
	if ev is InputEventMouseButton:
		var mb := ev as InputEventMouseButton
		if mb.pressed and mb.button_index == MOUSE_BUTTON_LEFT and current != null:
			current.use(_ctx, _ctx.mouse_world())
	elif ev is InputEventKey:
		var k := ev as InputEventKey
		if k.pressed and not k.echo:
			for t in tools:
				if t.hotkey != KEY_NONE and t.hotkey == k.keycode:
					select(t)
					return
