class_name SpawnCrowdTool
extends GameTool
## Налагодження: додає по 300 юнітів кожній фракції (тест продуктивності).

func _init() -> void:
	id = &"spawn_crowd"
	label = "Тест: натовп"
	hotkey = KEY_T
	accent = Color("8a8f9c")
	instant = true


func use(ctx: GameContext, _wpos: Vector2) -> void:
	var c := ctx.terrain.island_center
	ctx.sim.spawn_crowd(0, 300, c + Vector2(-430, 0), 300.0)
	ctx.sim.spawn_crowd(1, 300, c + Vector2(430, 0), 300.0)
	ctx.bus.toast_requested.emit("Додано по 300 юнітів")
