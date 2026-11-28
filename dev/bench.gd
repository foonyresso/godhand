extends SceneTree
## Бенчмарк симуляції без графіки:
##   godot --headless --path . --script res://dev/bench.gd -- 3000
## Показує середній час одного тіку (20 Гц => бюджет 50 мс) для N юнітів на фракцію.

func _init() -> void:
	var n := 1500
	var args := OS.get_cmdline_user_args()
	if args.size() > 0:
		n = int(args[0])
	var terrain := Terrain.new()
	terrain.generate(7)
	var db := ContentRegistry.make_unit_db()
	var sim := SimWorld.new(db, MapData.new(terrain.land, Cfg.MAP_W, Cfg.MAP_H, Cfg.PX))
	sim.trees.set_trees(terrain.tree_pos, terrain.tree_variant)
	var c := terrain.island_center
	sim.place_house(0, c + Vector2(-330, 40))
	sim.place_house(1, c + Vector2(330, -20))
	sim.spawn_crowd(0, n, c + Vector2(-300, 0), 420.0)
	sim.spawn_crowd(1, n, c + Vector2(300, 0), 420.0)
	print("Юнітів: %d + %d" % [sim.units.count[0], sim.units.count[1]])
	var total := 0.0
	var worst := 0.0
	var ticks := 200
	for i in ticks:
		var t0 := Time.get_ticks_usec()
		sim.tick(0.05)
		sim.events.list.clear()
		var ms := (Time.get_ticks_usec() - t0) / 1000.0
		total += ms
		worst = maxf(worst, ms)
		if i % 50 == 0:
			print("тік %d: %.1f мс, живих: %d / %d, стріл: %d" % [i, ms, sim.units.count[0], sim.units.count[1], sim.projectiles.n])
	print("Середній тік: %.2f мс, найгірший: %.2f мс (бюджет 50 мс)" % [total / ticks, worst])
	quit()
