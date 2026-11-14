class_name FxPool
extends Node2D
## Пул переспользуваних емітерів частинок для частих дрібних ефектів
## (удари, смерті, поява юнітів). Ніяких нових вузлів у бою.

var _sparks: Array[CPUParticles2D] = []
var _puffs: Array[CPUParticles2D] = []
var _glows: Array[CPUParticles2D] = []
var _si := 0
var _pi := 0
var _gi := 0


func _ready() -> void:
	z_index = 10
	for i in 28:
		_sparks.append(_make(5, 0.3, 40.0, 110.0, [Color(1, 0.92, 0.65, 1), Color(1, 0.5, 0.2, 0.8), Color(0.4, 0.1, 0.05, 0.0)], 1.5, 2.5, Vector2(0, 200), true, 180.0))
	for i in 16:
		_puffs.append(_make(7, 0.9, 10.0, 40.0, [Color(0.45, 0.4, 0.45, 0.6), Color(0.3, 0.28, 0.33, 0.35), Color(0.2, 0.2, 0.25, 0.0)], 3.0, 5.0, Vector2(0, -25), false, 180.0))
	for i in 16:
		_glows.append(_make(8, 0.8, 8.0, 40.0, [Color(1, 0.9, 0.6, 0.9), Color(1, 0.7, 0.3, 0.5), Color(1, 0.6, 0.2, 0.0)], 1.5, 3.0, Vector2(0, -40), true, 180.0))


func _make(amount: int, life: float, vmin: float, vmax: float, cols: Array, smin: float, smax: float, grav: Vector2, additive: bool, spread: float) -> CPUParticles2D:
	var p := CPUParticles2D.new()
	p.amount = amount
	p.lifetime = life
	p.one_shot = true
	p.emitting = false
	p.explosiveness = 0.95
	p.local_coords = false
	p.direction = Vector2.UP
	p.spread = spread
	p.initial_velocity_min = vmin
	p.initial_velocity_max = vmax
	p.gravity = grav
	p.scale_amount_min = smin
	p.scale_amount_max = smax
	p.color_ramp = make_gradient(cols)
	if additive:
		var m := CanvasItemMaterial.new()
		m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
		p.material = m
	add_child(p)
	return p


static func make_gradient(cols: Array) -> Gradient:
	var g := Gradient.new()
	var offs := PackedFloat32Array()
	var cs := PackedColorArray()
	for i in cols.size():
		offs.append(float(i) / float(cols.size() - 1))
		cs.append(cols[i])
	g.offsets = offs
	g.colors = cs
	return g


func spark(p: Vector2) -> void:
	_fire(_sparks[_si], p)
	_si = (_si + 1) % _sparks.size()


func puff(p: Vector2) -> void:
	_fire(_puffs[_pi], p)
	_pi = (_pi + 1) % _puffs.size()


func glow(p: Vector2) -> void:
	_fire(_glows[_gi], p)
	_gi = (_gi + 1) % _glows.size()


func _fire(e: CPUParticles2D, p: Vector2) -> void:
	e.position = p
	e.restart()
	e.emitting = true
