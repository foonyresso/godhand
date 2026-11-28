class_name DevArgs
extends RefCounted
## Службові аргументи для розробки (після `--`): godot --path . -- --duel --zoom=8
##   --demo           по дому кожної фракції
##   --duel           кілька одиночних бійців (перевірка анімацій)
##   --crowd          тестові натовпи
##   --meteor[=сек]   кинути метеорит у центр (за замовчуванням на 4-й секунді)
##   --zoom=1.5       стартовий зум
##   --look=x,y       зсув камери від центру острова
##   --shot=out.png   зберегти скріншот після --delay=секунд і вийти

static func apply(ctx: GameContext, main: Node) -> void:
	var args := OS.get_cmdline_user_args()
	if args.is_empty():
		return
	var c := ctx.terrain.island_center
	var cam := main.get_node("Camera") as Camera2D
	var sword := ctx.db.index_of(&"swordsman")
	var archer := ctx.db.index_of(&"archer")
	var shot := ""
	var delay := 6.0
	for a in args:
		if a == "--demo":
			ctx.sim.place_house(0, c + Vector2(-330, 40))
			ctx.sim.place_house(1, c + Vector2(330, -20))
		elif a == "--duel":
			ctx.sim.spawn_unit(0, sword, c + Vector2(-26, 0), c)
			ctx.sim.spawn_unit(1, sword, c + Vector2(26, 0), c)
			ctx.sim.spawn_unit(0, archer, c + Vector2(-110, 70), c)
			ctx.sim.spawn_unit(1, archer, c + Vector2(110, 70), c)
		elif a == "--crowd":
			ctx.sim.spawn_crowd(0, 300, c + Vector2(-430, 0), 300.0)
			ctx.sim.spawn_crowd(1, 300, c + Vector2(430, 0), 300.0)
		elif a.begins_with("--meteor"):
			var at := float(a.substr(9)) if a.contains("=") else 4.0
			main.get_tree().create_timer(at).timeout.connect(func() -> void:
				for t in ctx.tools.tools:
					if t.id == &"meteor":
						t.use(ctx, c))
		elif a.begins_with("--zoom="):
			cam.zoom = Vector2.ONE * float(a.substr(7))
		elif a.begins_with("--look="):
			var xy := a.substr(7).split(",")
			cam.position = Cfg.to_screen(c + Vector2(float(xy[0]), float(xy[1])))
		elif a.begins_with("--shot="):
			shot = a.substr(7)
		elif a.begins_with("--delay="):
			delay = float(a.substr(8))
	if shot != "":
		(main.get_node("Cursor") as Node2D).visible = false
		main.get_tree().create_timer(delay).timeout.connect(func() -> void:
			main.get_viewport().get_texture().get_image().save_png(shot)
			main.get_tree().quit())
