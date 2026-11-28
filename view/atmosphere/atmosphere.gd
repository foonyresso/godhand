class_name Atmosphere
extends Node
## Настрій: сутінкове освітлення (CanvasModulate), туман, віньєтка, світлячки.
## Сам читає камеру, нічого не вимагає від решти гри.

var _fog_mat: ShaderMaterial
var _motes: CPUParticles2D


func setup(_ctx: GameContext) -> void:
	var cm := CanvasModulate.new()
	cm.color = Color(0.62, 0.69, 0.90)
	add_child(cm)

	var layer := CanvasLayer.new()
	layer.layer = 2
	add_child(layer)
	var rect := ColorRect.new()
	rect.set_anchors_preset(Control.PRESET_FULL_RECT)
	rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_fog_mat = ShaderMaterial.new()
	_fog_mat.shader = load("res://shaders/fog.gdshader")
	rect.material = _fog_mat
	layer.add_child(rect)

	_motes = _make_motes()
	layer.add_child(_motes)


func _process(_dt: float) -> void:
	var cam := get_viewport().get_camera_2d()
	if cam == null:
		return
	var vp := get_viewport().get_visible_rect().size
	_fog_mat.set_shader_parameter("cam_pos", cam.position)
	_fog_mat.set_shader_parameter("zoom", cam.zoom.x)
	_fog_mat.set_shader_parameter("view_size", vp)
	_motes.position = vp * 0.5
	_motes.emission_rect_extents = vp * 0.5


func _make_motes() -> CPUParticles2D:
	var p := CPUParticles2D.new()
	p.amount = 60
	p.lifetime = 7.0
	p.preprocess = 7.0
	p.local_coords = true
	p.emission_shape = CPUParticles2D.EMISSION_SHAPE_RECTANGLE
	p.emission_rect_extents = Vector2(640, 360)
	p.direction = Vector2(1, -0.3)
	p.spread = 180.0
	p.initial_velocity_min = 3.0
	p.initial_velocity_max = 12.0
	p.gravity = Vector2.ZERO
	p.scale_amount_min = 1.5
	p.scale_amount_max = 2.5
	p.color_ramp = FxPool.make_gradient([Color(1, 0.9, 0.5, 0), Color(1, 0.88, 0.5, 0.7), Color(1, 0.8, 0.4, 0)])
	var m := CanvasItemMaterial.new()
	m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
	p.material = m
	return p
