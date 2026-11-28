class_name ClearAllTool
extends GameTool
## Налагодження: прибирає всіх юнітів і будинки.

func _init() -> void:
	id = &"clear_all"
	label = "Очистити"
	hotkey = KEY_R
	accent = Color("8a8f9c")
	instant = true


func use(ctx: GameContext, _wpos: Vector2) -> void:
	ctx.sim.clear_units_and_houses()
