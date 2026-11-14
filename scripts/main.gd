class_name Main
extends Node2D
## Оркестратор: збирає світ, веде симуляцію з фіксованим кроком, камера, ввід.
## Логіка — у SimWorld (sim/), малювання — у SimView (view/).

const TICK := 0.05            # 20 Гц симуляція
const MIN_ZOOM := 0.45
const MAX_ZOOM := 2.5

var terrain: Terrain
var sim: SimWorld
var view: SimView
var fx: FxPool
var cursor: CursorView
var hud: Hud
var cam: Camera2D
var fog_mat: ShaderMaterial
var motes: CPUParticles2D
var flash_rect: ColorRect
var tool := 0

var _acc := 0.0
var _drag := false
var _shake := 0.0
var _hud_t := 0.0


func _ready() -> void:
	randomize()
	var t0 := Time.get_ticks_msec()
	terrain = Terrain.new()
	terrain.generate(7)
	print("Рельєф згенеровано за %d мс" % (Time.get_ticks_msec() - t0))

	# Статичні вузли лежать у scenes/main.tscn (видно в редакторі),
	# а тут їх лише наповнюємо даними.
	$EditorPreview.queue_free()

	var ground := $Ground as Sprite2D
	ground.texture = ImageTexture.create_from_image(terrain.image)
	ground.scale = Vector2(Cfg.PX, Cfg.PX * Cfg.TILT)
	var gm := ShaderMaterial.new()
	gm.shader = load("res://shaders/ground.gdshader")
	ground.material = gm

	# --- симуляція ---
	sim = SimWorld.new(terrain.land, Cfg.MAP_W, Cfg.MAP_H, Cfg.PX)
	sim.set_trees(terrain.tree_pos, terrain.tree_variant)

	# --- візуал ---
	fx = $Fx as FxPool
	view = $View as SimView
	view.setup(sim, fx)
	view.rebuild()

	cursor = $Cursor as CursorView
	cursor.game = self

	cam = $Camera as Camera2D
	cam.position = Cfg.to_screen(terrain.island_center)

	_build_atmosphere()

	hud = $Hud as Hud
	hud.tool_selected.connect(func(id: int) -> void: tool = id)
	hud.clear_requested.connect(clear_all)
	hud.crowd_requested.connect(spawn_test_crowd)

	_dev_args()


func _build_atmosphere() -> void:
	var fog_layer := CanvasLayer.new()
	fog_layer.layer = 2
	add_child(fog_layer)
	var rect := ColorRect.new()
	rect.set_anchors_preset(Control.PRESET_FULL_RECT)
	rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	fog_mat = ShaderMaterial.new()
	fog_mat.shader = load("res://shaders/fog.gdshader")
	rect.material = fog_mat
	fog_layer.add_child(rect)

	# світлячки / пилинки в повітрі
	motes = CPUParticles2D.new()
	motes.amount = 60
	motes.lifetime = 7.0
	motes.preprocess = 7.0
	motes.local_coords = true
	motes.emission_shape = CPUParticles2D.EMISSION_SHAPE_RECTANGLE
	motes.emission_rect_extents = Vector2(640, 360)
	motes.direction = Vector2(1, -0.3)
	motes.spread = 180.0
	motes.initial_velocity_min = 3.0
	motes.initial_velocity_max = 12.0
	motes.gravity = Vector2.ZERO
	motes.scale_amount_min = 1.5
	motes.scale_amount_max = 2.5
	motes.color_ramp = FxPool.make_gradient([Color(1, 0.9, 0.5, 0), Color(1, 0.88, 0.5, 0.7), Color(1, 0.8, 0.4, 0)])
	var mm := CanvasItemMaterial.new()
	mm.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
	motes.material = mm
	fog_layer.add_child(motes)

	var flash_layer := CanvasLayer.new()
	flash_layer.layer = 3
	add_child(flash_layer)
	flash_rect = ColorRect.new()
	flash_rect.set_anchors_preset(Control.PRESET_FULL_RECT)
	flash_rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	flash_rect.color = Color(1, 0.9, 0.75, 0.0)
	flash_layer.add_child(flash_rect)


# ---------------------------------------------------------------- Кадр

func _process(dt: float) -> void:
	_acc = minf(_acc + dt, 0.25)
	var ticked := false
	while _acc >= TICK:
		sim.tick(TICK)
		_acc -= TICK
		ticked = true
	if ticked:
		view.rebuild()
	view.frame(_acc)

	_update_camera(dt)

	_hud_t -= dt
	if _hud_t <= 0.0:
		_hud_t = 0.25
		hud.set_counts(sim.count[0], sim.count[1], int(Engine.get_frames_per_second()))


func _update_camera(dt: float) -> void:
	var vp := get_viewport_rect().size
	var min_z := maxf(MIN_ZOOM, maxf(vp.x / Cfg.WORLD_SIZE.x, vp.y / (Cfg.WORLD_SIZE.y * Cfg.TILT)))
	var z := clampf(cam.zoom.x, min_z, MAX_ZOOM)
	cam.zoom = Vector2(z, z)

	var dir := Vector2.ZERO
	if Input.is_key_pressed(KEY_A) or Input.is_key_pressed(KEY_LEFT):
		dir.x -= 1
	if Input.is_key_pressed(KEY_D) or Input.is_key_pressed(KEY_RIGHT):
		dir.x += 1
	if Input.is_key_pressed(KEY_W) or Input.is_key_pressed(KEY_UP):
		dir.y -= 1
	if Input.is_key_pressed(KEY_S) or Input.is_key_pressed(KEY_DOWN):
		dir.y += 1
	if dir != Vector2.ZERO:
		cam.position += dir.normalized() * 800.0 / z * dt

	var half := vp / (2.0 * z)
	var world := Vector2(Cfg.WORLD_SIZE.x, Cfg.WORLD_SIZE.y * Cfg.TILT)
	cam.position.x = clampf(cam.position.x, half.x, maxf(half.x, world.x - half.x))
	cam.position.y = clampf(cam.position.y, half.y, maxf(half.y, world.y - half.y))

	_shake = move_toward(_shake, 0.0, 45.0 * dt)
	cam.offset = Vector2(randf_range(-1, 1), randf_range(-1, 1)) * _shake

	fog_mat.set_shader_parameter("cam_pos", cam.position)
	fog_mat.set_shader_parameter("zoom", z)
	fog_mat.set_shader_parameter("view_size", vp)
	motes.position = vp * 0.5
	motes.emission_rect_extents = vp * 0.5


func _unhandled_input(ev: InputEvent) -> void:
	if ev is InputEventMouseButton:
		var mb := ev as InputEventMouseButton
		if mb.pressed:
			match mb.button_index:
				MOUSE_BUTTON_LEFT:
					use_tool(mouse_world())
				MOUSE_BUTTON_WHEEL_UP:
					_zoom_at(1.12)
				MOUSE_BUTTON_WHEEL_DOWN:
					_zoom_at(1.0 / 1.12)
				MOUSE_BUTTON_RIGHT, MOUSE_BUTTON_MIDDLE:
					_drag = true
		elif mb.button_index == MOUSE_BUTTON_RIGHT or mb.button_index == MOUSE_BUTTON_MIDDLE:
			_drag = false
	elif ev is InputEventMouseMotion and _drag:
		cam.position -= (ev as InputEventMouseMotion).relative / cam.zoom.x
	elif ev is InputEventKey and (ev as InputEventKey).pressed and not (ev as InputEventKey).echo:
		match (ev as InputEventKey).keycode:
			KEY_1:
				hud.select_tool(0)
			KEY_2:
				hud.select_tool(1)
			KEY_3:
				hud.select_tool(2)
			KEY_R:
				clear_all()
			KEY_T:
				spawn_test_crowd()


func _zoom_at(factor: float) -> void:
	var vp := get_viewport_rect().size
	var old := cam.zoom.x
	var nz := clampf(old * factor, MIN_ZOOM, MAX_ZOOM)
	var m := get_viewport().get_mouse_position() - vp * 0.5
	var p := cam.position + m / old
	cam.zoom = Vector2(nz, nz)
	cam.position = p - m / nz


# ---------------------------------------------------------------- Дії гравця

func mouse_world() -> Vector2:
	return Cfg.to_world(get_global_mouse_position())


func pointer_over_ui() -> bool:
	return hud != null and hud.pointer_over_ui()


func use_tool(w: Vector2) -> void:
	match tool:
		0, 1:
			if sim.place_house(tool, w) == -1:
				hud.toast("Тут не можна поставити дім")
		2:
			cast_meteor(w)


func cast_meteor(w: Vector2) -> void:
	var m := Meteor.new()
	m.z_index = 12
	add_child(m)
	m.launch(w)
	m.impact.connect(_on_meteor_impact)


func _on_meteor_impact(w: Vector2) -> void:
	sim.blast(w, Cfg.METEOR_RADIUS)
	Explosion.spawn(self, w, Cfg.METEOR_RADIUS, sim.is_land(w), true)
	_shake = 16.0
	flash_rect.color.a = 0.32
	create_tween().tween_property(flash_rect, "color:a", 0.0, 0.3)


func clear_all() -> void:
	sim.clear_units_and_houses()
	view.clear_lights()
	view.rebuild()


## Тест продуктивності: сотні юнітів з обох боків.
func spawn_test_crowd() -> void:
	var c := terrain.island_center
	sim.spawn_crowd(0, 300, c + Vector2(-430, 0), 300.0)
	sim.spawn_crowd(1, 300, c + Vector2(430, 0), 300.0)
	hud.toast("Додано по 300 юнітів")


## Службові аргументи для розробки (після `--`):
##   --demo            одразу поставити по дому кожної фракції
##   --duel            кілька одиночних бійців (перевірка анімацій)
##   --crowd           додати тестові натовпи
##   --meteor[=сек]    кинути метеорит у центр (за замовчуванням на 4-й секунді)
##   --zoom=1.5        стартовий зум
##   --shot=out.png    зберегти скріншот після --delay=секунд і вийти
func _dev_args() -> void:
	var args := OS.get_cmdline_user_args()
	var c := terrain.island_center
	var shot := ""
	var delay := 6.0
	for a in args:
		if a == "--demo":
			sim.place_house(0, c + Vector2(-330, 40))
			sim.place_house(1, c + Vector2(330, -20))
		elif a == "--duel":
			# кілька одиночних бійців для перевірки анімацій
			sim.spawn_unit(0, SimWorld.Kind.SWORD, c + Vector2(-26, 0), c)
			sim.spawn_unit(1, SimWorld.Kind.SWORD, c + Vector2(26, 0), c)
			sim.spawn_unit(0, SimWorld.Kind.ARCHER, c + Vector2(-110, 70), c)
			sim.spawn_unit(1, SimWorld.Kind.ARCHER, c + Vector2(110, 70), c)
		elif a == "--crowd":
			spawn_test_crowd()
		elif a.begins_with("--meteor"):
			var at := float(a.substr(9)) if a.contains("=") else 4.0
			get_tree().create_timer(at).timeout.connect(func() -> void: cast_meteor(c))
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
		cursor.visible = false
		get_tree().create_timer(delay).timeout.connect(func() -> void:
			get_viewport().get_texture().get_image().save_png(shot)
			get_tree().quit())
