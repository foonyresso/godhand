class_name BuildHouseTool
extends GameTool
## Поставити дім фракції. Дім сам спавнить юнітів (див. sim/systems/house_system.gd).

var faction := 0


func _init(f: int) -> void:
	faction = f
	id = StringName("house_%d" % f)
	label = "Дім синіх" if f == 0 else "Дім червоних"
	hotkey = KEY_1 if f == 0 else KEY_2
	accent = Cfg.faction_color(f)


func use(ctx: GameContext, wpos: Vector2) -> void:
	if ctx.sim.place_house(faction, wpos) == -1:
		ctx.bus.toast_requested.emit("Тут не можна поставити дім")


func draw_cursor(canvas: CanvasItem, ctx: GameContext, wpos: Vector2) -> void:
	var ok := ctx.sim.can_place_house(wpos)
	var r := ctx.atlas.rect("h_%d" % faction)
	var col := Color(1, 1, 1, 0.65) if ok else Color(1.0, 0.3, 0.3, 0.55)
	var sz := Vector2(r.size) * 2.0
	var s := Cfg.to_screen(wpos)
	canvas.draw_texture_rect_region(ctx.atlas.texture, Rect2(s + Vector2(-sz.x * 0.5, -sz.y), sz), Rect2(r), col)
