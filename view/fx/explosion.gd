class_name Explosion
extends Node2D
## Вибух: спалах світла, ударна хвиля, вогонь, уламки, дим і кратер.

var radius := 120.0
var _t := 0.0
var _light: PointLight2D
var _big := true


## Створює вибух у шарі ефектів контексту. `big=false` — менший (напр. руйнування дому).
static func spawn(ctx: GameContext, wpos: Vector2, r: float, on_land: bool, big: bool = true) -> void:
	var e := Explosion.new()
	e.radius = r
	e._big = big
	e.position = Cfg.to_screen(wpos)
	ctx.fx_root.add_child(e)
	e._boom(ctx.fx_root, ctx.decals_root, on_land)


func _boom(fx_layer: Node, decals: Node, on_land: bool) -> void:
	var m := CanvasItemMaterial.new()
	m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
	material = m
	_light = PointLight2D.new()
	_light.texture = MiscArt.light_texture()
	_light.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	_light.color = Color(1.0, 0.62, 0.3) if on_land else Color(0.6, 0.8, 1.0)
	_light.energy = 4.0 if _big else 2.0
	_light.texture_scale = radius / 32.0
	_light.position = Vector2(0, -8)
	add_child(_light)

	var k := 1.0 if _big else 0.5
	var p := position + Vector2(0, -6)
	if on_land:
		_burst(fx_layer, p, int(70 * k), 0.8, 80.0, 340.0, [Color(1, 0.95, 0.7, 1), Color(1, 0.55, 0.15, 0.9), Color(0.5, 0.1, 0.05, 0.5), Color(0.1, 0.05, 0.05, 0.0)], 3.0, 7.0, Vector2.ZERO, true, 180.0)
		var dcols := [Color(1, 1, 1, 1), Color(0.75, 0.7, 0.68, 1), Color(0.4, 0.36, 0.34, 0.0)]
		for kind in 3:
			_burst(fx_layer, p, maxi(3, int(12 * k)), 1.1, 160.0, 460.0, dcols, 1.0, 1.7, Vector2(0, 900), false, 75.0, MiscArt.debris(kind))
		_burst(fx_layer, p, int(22 * k), 2.4, 20.0, 80.0, [Color(0.3, 0.28, 0.32, 0.55), Color(0.2, 0.2, 0.25, 0.35), Color(0.12, 0.12, 0.16, 0.0)], 7.0, 14.0, Vector2(0, -35), false, 180.0)
		_burst(fx_layer, p, int(28 * k), 2.2, 40.0, 190.0, [Color(1, 0.8, 0.4, 1), Color(1, 0.4, 0.1, 0.8), Color(0.4, 0.1, 0.0, 0.0)], 1.5, 2.5, Vector2(0, 220), true, 180.0)
		var c := Crater.new()
		c.r = radius * (0.7 if _big else 0.45)
		c.position = position
		decals.add_child(c)
		c.fade()
	else:
		_burst(fx_layer, p, int(60 * k), 1.0, 100.0, 380.0, [Color(0.9, 0.97, 1, 0.95), Color(0.5, 0.75, 0.9, 0.7), Color(0.4, 0.6, 0.8, 0.0)], 2.5, 5.5, Vector2(0, 800), false, 70.0)
		_burst(fx_layer, p, int(18 * k), 1.8, 20.0, 70.0, [Color(0.8, 0.88, 0.95, 0.5), Color(0.6, 0.7, 0.8, 0.0)], 6.0, 12.0, Vector2(0, -25), false, 180.0)


func _burst(layer: Node, p: Vector2, amount: int, life: float, vmin: float, vmax: float, cols: Array, smin: float, smax: float, grav: Vector2, additive: bool, spread: float, tex: Texture2D = null) -> void:
	var e := CPUParticles2D.new()
	e.amount = amount
	e.lifetime = life
	e.one_shot = true
	e.explosiveness = 0.97
	e.local_coords = false
	e.direction = Vector2.UP
	e.spread = spread
	e.initial_velocity_min = vmin
	e.initial_velocity_max = vmax
	e.gravity = grav
	e.scale_amount_min = smin
	e.scale_amount_max = smax
	e.color_ramp = FxPool.make_gradient(cols)
	if tex != null:                                   # уламки: текстура, що крутиться
		e.texture = tex
		e.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
		e.angle_min = -180.0
		e.angle_max = 180.0
		e.angular_velocity_min = -520.0
		e.angular_velocity_max = 520.0
	e.position = p
	if additive:
		var m := CanvasItemMaterial.new()
		m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
		e.material = m
	e.finished.connect(e.queue_free)
	layer.add_child(e)
	e.emitting = true


func _process(dt: float) -> void:
	_t += dt
	_light.energy = (4.0 if _big else 2.0) * pow(maxf(0.0, 1.0 - _t / 0.9), 2.0)
	queue_redraw()
	if _t > 1.0:
		queue_free()


func _draw() -> void:
	var u := _t / 0.55
	if u >= 1.0:
		return
	var r := radius * 1.15 * (1.0 - pow(1.0 - u, 3.0))
	var pts := PackedVector2Array()
	for i in 49:
		var a := TAU * i / 48.0
		pts.append(Vector2(cos(a) * r, sin(a) * r * Cfg.TILT))
	draw_colored_polygon(pts, Color(1.0, 0.5, 0.2, 0.28 * (1.0 - u)))
	draw_polyline(pts, Color(1.0, 0.82, 0.55, 1.0 - u), 3.0 + 6.0 * (1.0 - u))
	draw_circle(Vector2(0, -10), 46.0 * (1.0 - u) + 10.0, Color(1.0, 0.9, 0.7, 0.8 * (1.0 - u)))
