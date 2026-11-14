class_name ArrowView
extends Node2D
## Стріли в польоті: окремий MultiMesh, оновлюється щокадру (стріл небагато),
## політ по дузі з поворотом уздовж траєкторії.

const MAX_ARROWS := 1024
const SCALE := 2.0

var _sim: SimWorld
var _mm: MultiMesh
var _buf := InstanceBuffer.new()
var _uv: Vector4
var _size := Vector2.ZERO


func setup(ctx: GameContext) -> void:
	_sim = ctx.sim
	_uv = ctx.atlas.uv("arrow")
	_size = Vector2(_uv.z * ctx.atlas.size.x, _uv.w * ctx.atlas.size.y) * SCALE
	var mat := ShaderMaterial.new()
	mat.shader = load("res://shaders/sprite_batch.gdshader") as Shader
	_mm = MultiMesh.new()
	_mm.transform_format = MultiMesh.TRANSFORM_2D
	_mm.use_colors = true
	_mm.use_custom_data = true
	var q := QuadMesh.new()
	q.size = Vector2(1, 1)
	_mm.mesh = q
	_mm.instance_count = MAX_ARROWS
	_mm.visible_instance_count = 0
	_buf.resize(MAX_ARROWS)
	var inst := MultiMeshInstance2D.new()
	inst.multimesh = _mm
	inst.texture = ctx.atlas.texture
	inst.material = mat
	add_child(inst)


func frame(since_tick: float) -> void:
	var p := _sim.projectiles
	var n := mini(p.n, MAX_ARROWS)
	for i in n:
		var u := clampf((p.t[i] + since_tick) / p.dur[i], 0.0, 1.0)
		var u2 := minf(u + 0.04, 1.0)
		var arc := clampf(p.from[i].distance_to(p.to[i]) * 0.22, 12.0, 46.0)
		var a := _pos(p.from[i], p.to[i], u, arc)
		var b := _pos(p.from[i], p.to[i], u2, arc)
		var ang := (b - a).angle() if b.distance_squared_to(a) > 0.0001 else 0.0
		_buf.put_rot(i, _size.x, _size.y, cos(ang), sin(ang), a.x, a.y, 0.0, 0.0, 0, 1.0, _uv)
	_mm.buffer = _buf.data
	_mm.visible_instance_count = n


func _pos(from: Vector2, to: Vector2, u: float, arc: float) -> Vector2:
	var w := from.lerp(to, u)
	return Vector2(w.x, w.y * Cfg.TILT - (4.0 * arc * u * (1.0 - u) + 12.0))
