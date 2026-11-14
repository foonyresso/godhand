class_name BatchView
extends Node2D
## Малює юнітів, дерева й будинки: три MultiMesh (тіні, спрайти з анімацією).
## Усе в одному відсортованому батчі, тому крізь дерева юніти перекриваються правильно.

var _writer: EntityWriter
var _sprite_mm: MultiMesh
var _shadow_mm: MultiMesh
var _sprite_mat: ShaderMaterial
var _shadow_mat: ShaderMaterial
var _capacity := 4096


func setup(ctx: GameContext) -> void:
	var atlas := ctx.atlas
	_writer = EntityWriter.new(ctx.sim, atlas)

	_shadow_mat = ShaderMaterial.new()
	_shadow_mat.shader = load("res://shaders/sprite_batch.gdshader") as Shader
	_sprite_mat = ShaderMaterial.new()
	_sprite_mat.shader = load("res://shaders/unit_batch.gdshader") as Shader
	_sprite_mat.set_shader_parameter("atlas_px", atlas.size)
	_sprite_mat.set_shader_parameter("part_uv", atlas.part_uv_array())
	_sprite_mat.set_shader_parameter("static_uv", atlas.static_uv_array())
	_sprite_mat.set_shader_parameter("variant_anim", atlas.variant_anim_array())

	_shadow_mm = _make_mm(_shadow_mat, atlas, null)
	_sprite_mm = _make_mm(_sprite_mat, atlas, BodyMesh.build())


func _make_mm(mat: ShaderMaterial, atlas: Atlas, mesh: Mesh) -> MultiMesh:
	var mm := MultiMesh.new()
	mm.transform_format = MultiMesh.TRANSFORM_2D
	mm.use_colors = true
	mm.use_custom_data = true
	if mesh == null:
		var q := QuadMesh.new()
		q.size = Vector2(1, 1)
		mesh = q
	mm.mesh = mesh
	mm.instance_count = _capacity
	mm.visible_instance_count = 0
	var inst := MultiMeshInstance2D.new()
	inst.multimesh = mm
	inst.texture = atlas.texture
	inst.material = mat
	add_child(inst)
	return mm


## Раз на тік симуляції: перебудувати буфери.
func rebuild() -> void:
	var need := _writer.max_entities()
	if need > _capacity:
		_capacity = maxi(need, _capacity * 2)
		_sprite_mm.instance_count = _capacity
		_shadow_mm.instance_count = _capacity
		_writer.grow(_capacity)
	_writer.write()
	_sprite_mm.buffer = _writer.sprites.data
	_sprite_mm.visible_instance_count = _writer.count
	_shadow_mm.buffer = _writer.shadows.data
	_shadow_mm.visible_instance_count = _writer.count


## Раз на кадр: між тіками шейдер екстраполює рух.
func frame(since_tick: float) -> void:
	_sprite_mat.set_shader_parameter("since_tick", since_tick)
	_shadow_mat.set_shader_parameter("since_tick", since_tick)
