class_name MeteorTool
extends GameTool
## Рука божа: метеорит. Падає з ефектом, б'є по площі, відкидає юнітів, палить дерева.

const RADIUS := 120.0


func _init() -> void:
	id = &"meteor"
	label = "Метеорит"
	hotkey = KEY_3
	accent = Color("e8873a")


func use(ctx: GameContext, wpos: Vector2) -> void:
	var m := MeteorFx.new()
	m.z_index = 12
	ctx.fx_root.add_child(m)
	m.launch(wpos)
	m.impact.connect(func(w: Vector2) -> void: _on_impact(ctx, w))


func _on_impact(ctx: GameContext, w: Vector2) -> void:
	ctx.sim.blast(w, RADIUS)
	Explosion.spawn(ctx, w, RADIUS, ctx.sim.is_land(w), true)
	ctx.bus.shake_requested.emit(16.0)
	ctx.bus.flash_requested.emit(0.32)


func draw_cursor(canvas: CanvasItem, _ctx: GameContext, wpos: Vector2) -> void:
	var s := Cfg.to_screen(wpos)
	var pts := PackedVector2Array()
	for i in 49:
		var ang := TAU * i / 48.0
		pts.append(s + Vector2(cos(ang), sin(ang) * Cfg.TILT) * RADIUS)
	canvas.draw_polyline(pts, Color(1.0, 0.45, 0.15, 0.8), 2.0)
	canvas.draw_line(s + Vector2(-8, 0), s + Vector2(8, 0), Color(1, 0.6, 0.3, 0.9), 2.0)
	canvas.draw_line(s + Vector2(0, -8), s + Vector2(0, 8), Color(1, 0.6, 0.3, 0.9), 2.0)
