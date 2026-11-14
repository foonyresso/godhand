class_name SimView
extends Node2D
## Візуал симуляції. Лише ЧИТАЄ масиви SimWorld і малює їх батчами:
##  - тіні, юніти, дерева й будинки — один MultiMesh, відсортований по Y;
##  - стріли — окремий MultiMesh;
##  - світло будинків і ефекти за подіями симуляції.
## Буфер перебудовується раз на тік симуляції, а між тіками рух екстраполює шейдер.

const STRIDE := 16        # 8 (трансформ) + 4 (колір) + 4 (кастомні дані)
const SCALE := 2.0
const Y_BUCKETS := 1800
const MAX_HIT_FX := 10    # скільки іскор на тік показуємо (решту пропускаємо)
const MAX_DEATH_FX := 6

var sim: SimWorld
var fx: FxPool
var _atlas: PixelArt.AtlasData
var _sprite_mm: MultiMesh
var _shadow_mm: MultiMesh
var _arrow_mm: MultiMesh
var _sprite_mat: ShaderMaterial
var _shadow_mat: ShaderMaterial
var _sbuf := PackedFloat32Array()
var _hbuf := PackedFloat32Array()
var _abuf := PackedFloat32Array()
var _capacity := 0
var _codes := PackedInt32Array()
var _keys := PackedInt32Array()
var _sorted := PackedInt32Array()
var _buckets := PackedInt32Array()
var _lights: Dictionary = {}     # id дому -> PointLight2D
var _light_tex: ImageTexture
var _uv := {}
var drawn_units := 0


func setup(p_sim: SimWorld, p_fx: FxPool) -> void:
	sim = p_sim
	fx = p_fx
	_atlas = PixelArt.atlas()
	_light_tex = PixelArt.light_texture()
	for k in _atlas.rects:
		_uv[k] = _atlas.uv(k)
	_buckets.resize(Y_BUCKETS + 2)

	var quad_shader := load("res://shaders/sprite_batch.gdshader") as Shader
	_shadow_mat = ShaderMaterial.new()
	_shadow_mat.shader = quad_shader
	var arrow_mat := ShaderMaterial.new()
	arrow_mat.shader = quad_shader

	# Юніти, дерева й будинки: анімований меш з 8 частин + шейдер-скелет
	_sprite_mat = ShaderMaterial.new()
	_sprite_mat.shader = load("res://shaders/unit_batch.gdshader") as Shader
	_sprite_mat.set_shader_parameter("atlas_px", _atlas.size)
	var part_uv: Array[Vector4] = []
	for v in 4:
		for i in 8:
			part_uv.append(_uv["p_%d_%d" % [v, i]])
	_sprite_mat.set_shader_parameter("part_uv", part_uv)
	var static_uv: Array[Vector4] = [_uv["t_0"], _uv["t_1"], _uv["t_2"], _uv["h_0"], _uv["h_1"], Vector4(), Vector4(), Vector4()]
	_sprite_mat.set_shader_parameter("static_uv", static_uv)

	_shadow_mm = _make_mm(_shadow_mat, 4096, null)
	_sprite_mm = _make_mm(_sprite_mat, 4096, _body_mesh())
	_arrow_mm = _make_mm(arrow_mat, 1024, null)
	_capacity = 4096
	_sbuf.resize(_capacity * STRIDE)
	_hbuf.resize(_capacity * STRIDE)
	_abuf.resize(1024 * STRIDE)
	_codes.resize(_capacity)
	_keys.resize(_capacity)
	_sorted.resize(_capacity)


## Меш юніта: 8 чотирикутників. Кути (0..1) лежать у VERTEX, а справжню геометрію
## частин рахує шейдер за VERTEX_ID (4 вершини на частину).
func _body_mesh() -> ArrayMesh:
	var verts := PackedVector2Array()
	var idx := PackedInt32Array()
	for part in 8:
		var b := part * 4
		verts.append_array(PackedVector2Array([Vector2(0, 0), Vector2(1, 0), Vector2(1, 1), Vector2(0, 1)]))
		idx.append_array(PackedInt32Array([b, b + 1, b + 2, b, b + 2, b + 3]))
	var arrays := []
	arrays.resize(Mesh.ARRAY_MAX)
	arrays[Mesh.ARRAY_VERTEX] = verts
	arrays[Mesh.ARRAY_TEX_UV] = verts
	arrays[Mesh.ARRAY_INDEX] = idx
	var m := ArrayMesh.new()
	m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
	return m


func _make_mm(mat: ShaderMaterial, n: int, mesh: Mesh) -> MultiMesh:
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_2D
	mm.use_colors = true
	mm.use_custom_data = true
	if mesh == null:
		var q := QuadMesh.new()
		q.size = Vector2(1, 1)
		mesh = q
	mm.mesh = mesh
	mm.instance_count = n
	mm.visible_instance_count = 0
	var inst := MultiMeshInstance2D.new()
	inst.multimesh = mm
	inst.texture = _atlas.texture
	inst.material = mat
	add_child(inst)
	return mm


## Викликати раз на кадр. since_tick — час, що минув від останнього тіку симуляції.
func frame(since_tick: float) -> void:
	_sprite_mat.set_shader_parameter("since_tick", since_tick)
	_shadow_mat.set_shader_parameter("since_tick", since_tick)
	_update_arrows(since_tick)
	var t := Time.get_ticks_msec() * 0.001
	for h in _lights:
		var l: PointLight2D = _lights[h]
		l.energy = 0.85 + sin(t * 6.0 + h * 1.7) * 0.06 + sin(t * 13.0 + h) * 0.04


## Викликати після кожного тіку симуляції.
func rebuild() -> void:
	_rebuild_batch()
	_sync_lights()
	_handle_events()


# ---------------------------------------------------------------- Батч

func _rebuild_batch() -> void:
	var s := sim
	var need := s.hi + s.tree_pos.size() + s.h_alive.size() + 8
	if need > _capacity:
		_capacity = maxi(need, _capacity * 2)
		_sprite_mm.instance_count = _capacity
		_shadow_mm.instance_count = _capacity
		_sprite_mm.visible_instance_count = 0
		_sbuf.resize(_capacity * STRIDE)
		_hbuf.resize(_capacity * STRIDE)
		_codes.resize(_capacity)
		_keys.resize(_capacity)
		_sorted.resize(_capacity)

	# 1) збираємо список видимих сутностей та їхні ключі сортування (екранний Y ніг)
	var n := 0
	var tilt := Cfg.TILT
	for i in s.hi:
		if s.alive[i] != 0:
			_codes[n] = i
			_keys[n] = clampi(int(s.pos[i].y * tilt), 0, Y_BUCKETS)
			n += 1
	drawn_units = n
	for t in s.tree_pos.size():
		if s.tree_alive[t] == 1:
			_codes[n] = 1000000 + t
			_keys[n] = clampi(int(s.tree_pos[t].y * tilt), 0, Y_BUCKETS)
			n += 1
	for h in s.h_alive.size():
		if s.h_alive[h]:
			_codes[n] = 2000000 + h
			_keys[n] = clampi(int((s.h_pos[h] as Vector2).y * tilt), 0, Y_BUCKETS)
			n += 1

	# 2) сортування підрахунком по Y — O(n)
	_buckets.fill(0)
	for k in n:
		_buckets[_keys[k] + 1] += 1
	for b in Y_BUCKETS + 1:
		_buckets[b + 1] += _buckets[b]
	for k in n:
		var key := _keys[k]
		_sorted[_buckets[key]] = _codes[k]
		_buckets[key] += 1

	# 3) заповнюємо буфери
	for k in n:
		var code := _sorted[k]
		if code < 1000000:
			_write_unit(k, code)
		elif code < 2000000:
			_write_tree(k, code - 1000000)
		else:
			_write_house(k, code - 2000000)

	_sprite_mm.buffer = _sbuf
	_sprite_mm.visible_instance_count = n
	_shadow_mm.buffer = _hbuf
	_shadow_mm.visible_instance_count = n


func _put(buf: PackedFloat32Array, k: int, w: float, h: float, ox: float, oy: float, vx: float, vy: float, flags: int, alpha: float, uv: Vector4, ca: float = 1.0, sa: float = 0.0) -> void:
	# (для тіней, стріл; юніти й статика пишуться через _put_body)
	var o := k * STRIDE
	buf[o] = w * ca
	buf[o + 1] = -h * sa
	buf[o + 2] = 0.0
	buf[o + 3] = ox
	buf[o + 4] = w * sa
	buf[o + 5] = h * ca
	buf[o + 6] = 0.0
	buf[o + 7] = oy
	buf[o + 8] = vx
	buf[o + 9] = vy
	buf[o + 10] = float(flags)
	buf[o + 11] = alpha
	buf[o + 12] = uv.x
	buf[o + 13] = uv.y
	buf[o + 14] = uv.z
	buf[o + 15] = uv.w


func _shadow(k: int, fx_pos: Vector2, w: float, h: float, vel: Vector2, alpha: float) -> void:
	_put(_hbuf, k, w, h, fx_pos.x, fx_pos.y - 1.0, vel.x, vel.y, 0, alpha, _uv["shadow"])


func _put_body(k: int, ox: float, oy: float, vx: float, vy: float, flags: int, alpha: float, variant: float, t: float, seed: float) -> void:
	var o := k * STRIDE
	var buf := _sbuf
	buf[o] = SCALE
	buf[o + 1] = 0.0
	buf[o + 2] = 0.0
	buf[o + 3] = ox
	buf[o + 4] = 0.0
	buf[o + 5] = SCALE
	buf[o + 6] = 0.0
	buf[o + 7] = oy
	buf[o + 8] = vx
	buf[o + 9] = vy
	buf[o + 10] = float(flags)
	buf[o + 11] = alpha
	buf[o + 12] = variant
	buf[o + 13] = t
	buf[o + 14] = seed
	buf[o + 15] = 0.0


func _write_unit(k: int, i: int) -> void:
	var s := sim
	var p := s.pos[i]
	var feet := Vector2(p.x, p.y * Cfg.TILT)
	var variant := float(s.kind[i] * 2 + s.fac[i])
	var seed := s.phase[i] / TAU
	var flags := 4 if s.face_left[i] == 1 else 0
	if s.alive[i] == 2:
		var u := 1.0 - s.dying[i] / SimWorld.DEATH_TIME
		var alpha := clampf(s.dying[i] / 0.5, 0.0, 1.0)
		_put_body(k, feet.x, feet.y, 0.0, 0.0, flags | 32, alpha, variant, u, seed)
		_shadow(k, feet, 20.0, 9.0, Vector2.ZERO, alpha)
		return
	var v := s.vel[i]
	var vs := Vector2(v.x, v.y * Cfg.TILT)
	var t := 0.0
	if v.length_squared() > 1.0:
		flags |= 1
	if s.flash[i] > 0.0:
		flags |= 2
	if s.atk_t[i] < SimWorld.ATTACK_ANIM[s.kind[i]]:
		flags |= 16
		t = s.atk_t[i]
	_put_body(k, feet.x, feet.y, vs.x, vs.y, flags, 1.0, variant, t, seed)
	_shadow(k, feet, 20.0, 9.0, vs, 1.0)


func _write_tree(k: int, t: int) -> void:
	var s := sim
	var p := s.tree_pos[t]
	var feet := Vector2(p.x, p.y * Cfg.TILT)
	_put_body(k, feet.x, feet.y, 0.0, 0.0, 8, 1.0, 100.0 + s.tree_variant[t], 0.0, 0.0)
	_shadow(k, feet, 30.0, 12.0, Vector2.ZERO, 1.0)


func _write_house(k: int, hid: int) -> void:
	var s := sim
	var p: Vector2 = s.h_pos[hid]
	var feet := Vector2(p.x, p.y * Cfg.TILT)
	var flags := 2 if s.h_flash[hid] > 0.0 else 0
	_put_body(k, feet.x, feet.y, 0.0, 0.0, flags, 1.0, 103.0 + s.h_fac[hid], 0.0, 0.0)
	_shadow(k, feet, 84.0, 28.0, Vector2.ZERO, 1.0)


# ---------------------------------------------------------------- Стріли

func _update_arrows(since_tick: float) -> void:
	var s := sim
	var n := mini(s.pc, 1024)
	var uv: Vector4 = _uv["arrow"]
	var w := uv.z * _atlas.size.x * SCALE
	var h := uv.w * _atlas.size.y * SCALE
	for i in n:
		var dur := s.p_dur[i]
		var u := clampf((s.p_t[i] + since_tick) / dur, 0.0, 1.0)
		var u2 := minf(u + 0.04, 1.0)
		var dist := s.p_from[i].distance_to(s.p_to[i])
		var arc := clampf(dist * 0.22, 12.0, 46.0)
		var a := _arrow_pos(s.p_from[i], s.p_to[i], u, arc)
		var b := _arrow_pos(s.p_from[i], s.p_to[i], u2, arc)
		var ang := (b - a).angle() if b.distance_squared_to(a) > 0.0001 else 0.0
		var ca := cos(ang)
		var sa := sin(ang)
		var o := i * STRIDE
		_abuf[o] = w * ca
		_abuf[o + 1] = -h * sa
		_abuf[o + 2] = 0.0
		_abuf[o + 3] = a.x
		_abuf[o + 4] = w * sa
		_abuf[o + 5] = h * ca
		_abuf[o + 6] = 0.0
		_abuf[o + 7] = a.y
		_abuf[o + 8] = 0.0
		_abuf[o + 9] = 0.0
		_abuf[o + 10] = 0.0
		_abuf[o + 11] = 1.0
		_abuf[o + 12] = uv.x
		_abuf[o + 13] = uv.y
		_abuf[o + 14] = uv.z
		_abuf[o + 15] = uv.w
	_arrow_mm.buffer = _abuf
	_arrow_mm.visible_instance_count = n


func _arrow_pos(from: Vector2, to: Vector2, u: float, arc: float) -> Vector2:
	var w := from.lerp(to, u)
	return Vector2(w.x, w.y * Cfg.TILT - (4.0 * arc * u * (1.0 - u) + 12.0))


# ---------------------------------------------------------------- Світло будинків

func _sync_lights() -> void:
	var s := sim
	for h in s.h_alive.size():
		var alive: bool = s.h_alive[h]
		if alive and not _lights.has(h):
			var l := PointLight2D.new()
			l.texture = _light_tex
			l.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
			l.texture_scale = 1.3
			l.energy = 0.85
			l.color = Color(1.0, 0.74, 0.45)
			var p: Vector2 = s.h_pos[h]
			l.position = Vector2(p.x, p.y * Cfg.TILT - 6.0)
			add_child(l)
			_lights[h] = l
		elif not alive and _lights.has(h):
			(_lights[h] as PointLight2D).queue_free()
			_lights.erase(h)


func clear_lights() -> void:
	for h in _lights:
		(_lights[h] as PointLight2D).queue_free()
	_lights.clear()


# ---------------------------------------------------------------- Події -> ефекти

func _handle_events() -> void:
	var hits := 0
	var deaths := 0
	for e in sim.events:
		var sp := Vector2(e[1], e[2] * Cfg.TILT)
		match int(e[0]):
			SimWorld.Ev.HIT:
				if hits < MAX_HIT_FX:
					hits += 1
					fx.spark(sp + Vector2(0, -14))
			SimWorld.Ev.DEATH:
				if deaths < MAX_DEATH_FX:
					deaths += 1
					fx.puff(sp + Vector2(0, -6))
			SimWorld.Ev.SPAWN:
				fx.glow(sp + Vector2(0, -10))
			SimWorld.Ev.MISS:
				pass
			SimWorld.Ev.HOUSE_DEAD:
				Explosion.spawn(get_parent(), Vector2(e[1], e[2]), 70.0, true, false)
			SimWorld.Ev.TREE_BURN:
				fx.puff(sp + Vector2(0, -16))
	sim.events.clear()
