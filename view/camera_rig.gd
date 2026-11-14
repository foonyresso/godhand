class_name CameraRig
extends Camera2D
## Камера: WASD/стрілки, перетягування ПКМ/СКМ, зум до курсора, межі карти, тряска.

const MIN_ZOOM := 0.45
const MAX_ZOOM := 2.5
const PAN_SPEED := 800.0

var _drag := false
var _shake := 0.0


func setup(ctx: GameContext) -> void:
	position = Cfg.to_screen(ctx.terrain.island_center)
	ctx.bus.shake_requested.connect(func(a: float) -> void: _shake = maxf(_shake, a))


func _process(dt: float) -> void:
	var vp := get_viewport_rect().size
	var world := Vector2(Cfg.WORLD_SIZE.x, Cfg.WORLD_SIZE.y * Cfg.TILT)
	var min_z := maxf(MIN_ZOOM, maxf(vp.x / world.x, vp.y / world.y))
	var z := clampf(zoom.x, min_z, MAX_ZOOM)
	zoom = Vector2(z, z)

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
		position += dir.normalized() * PAN_SPEED / z * dt

	var half := vp / (2.0 * z)
	position.x = clampf(position.x, half.x, maxf(half.x, world.x - half.x))
	position.y = clampf(position.y, half.y, maxf(half.y, world.y - half.y))

	_shake = move_toward(_shake, 0.0, 45.0 * dt)
	offset = Vector2(randf_range(-1, 1), randf_range(-1, 1)) * _shake


func _unhandled_input(ev: InputEvent) -> void:
	if ev is InputEventMouseButton:
		var mb := ev as InputEventMouseButton
		if mb.pressed:
			match mb.button_index:
				MOUSE_BUTTON_WHEEL_UP:
					_zoom_at(1.12)
				MOUSE_BUTTON_WHEEL_DOWN:
					_zoom_at(1.0 / 1.12)
				MOUSE_BUTTON_RIGHT, MOUSE_BUTTON_MIDDLE:
					_drag = true
		elif mb.button_index == MOUSE_BUTTON_RIGHT or mb.button_index == MOUSE_BUTTON_MIDDLE:
			_drag = false
	elif ev is InputEventMouseMotion and _drag:
		position -= (ev as InputEventMouseMotion).relative / zoom.x


func _zoom_at(factor: float) -> void:
	var vp := get_viewport_rect().size
	var old := zoom.x
	var nz := clampf(old * factor, MIN_ZOOM, MAX_ZOOM)
	var m := get_viewport().get_mouse_position() - vp * 0.5
	var p := position + m / old
	zoom = Vector2(nz, nz)
	position = p - m / nz
