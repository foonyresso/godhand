class_name Main
extends Node2D
## Складає гру з модулів (лише проводка, без логіки гри).
## Вузли беруться зі сцени scenes/main.tscn; якщо якогось нема (чи в сцені
## лишився старий вузол іншого типу), він створюється тут.

var ctx: GameContext


func _ready() -> void:
	randomize()
	var t0 := Time.get_ticks_msec()
	ctx = _build_context()
	print("Світ згенеровано за %d мс" % (Time.get_ticks_msec() - t0))

	var preview := get_node_or_null("EditorPreview")
	if preview != null:
		preview.queue_free()

	# Порядок вузлів = порядок малювання: земля, декали, сутності, ефекти, курсор
	(_module("Ground", GroundView) as GroundView).setup(ctx)
	ctx.decals_root = _plain_node("Decals")
	var view := _module("View", SimView) as SimView
	ctx.fx = _module("Fx", FxPool) as FxPool
	ctx.fx_root = ctx.fx
	ctx.tools = _module("Tools", ToolController) as ToolController
	ctx.tools.setup(ctx)
	(_module("Cursor", CursorView) as CursorView).setup(ctx)
	(_module("Camera", CameraRig) as CameraRig).setup(ctx)
	(_module("Atmosphere", Atmosphere) as Atmosphere).setup(ctx)
	view.setup(ctx)
	(_module("CombatFx", CombatFx) as CombatFx).setup(ctx)
	(_module("DestructionFx", DestructionFx) as DestructionFx).setup(ctx)
	(_module("ScreenFlash", ScreenFlash) as ScreenFlash).setup(ctx)
	(_module("Hud", Hud) as Hud).setup(ctx)
	(_module("SimDriver", SimDriver) as SimDriver).setup(ctx, view)

	DevArgs.apply(ctx, self)


func _build_context() -> GameContext:
	var c := GameContext.new()
	c.root = self
	c.bus = EventBus.new()
	c.terrain = Terrain.new()
	c.terrain.generate(7)
	c.db = ContentRegistry.make_unit_db()
	var map := MapData.new(c.terrain.land, Cfg.MAP_W, Cfg.MAP_H, Cfg.PX)
	c.sim = SimWorld.new(c.db, map)
	c.sim.trees.set_trees(c.terrain.tree_pos, c.terrain.tree_variant)
	c.atlas = Atlas.new(c.db)
	RecordStore.load_into(c.sim.colony)
	return c


## Вузол із потрібним скриптом: бере зі сцени або створює.
func _module(node_name: String, script: GDScript) -> Node:
	var n := get_node_or_null(node_name)
	if n != null and n.get_script() == script:
		return n
	if n != null:
		n.name = node_name + "_old"
		n.queue_free()
	var fresh: Node = script.new()
	fresh.name = node_name
	add_child(fresh)
	return fresh


## Простий Node2D без скрипта (шар для декалей).
func _plain_node(node_name: String) -> Node2D:
	var n := get_node_or_null(node_name) as Node2D
	if n == null:
		n = Node2D.new()
		n.name = node_name
		add_child(n)
	return n
