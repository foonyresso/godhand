class_name MovementSystem
extends RefCounted
## Рух юнітів по суші: крок з ковзанням уздовж берега, блукання, відкидання.

var _u: UnitStore
var _map: MapData
var _db: UnitDb


func _init(units: UnitStore, map: MapData, db: UnitDb) -> void:
	_u = units
	_map = map
	_db = db


## Зсув на v, якщо там суша (з ковзанням по осях). Повертає фактичний зсув.
func step(i: int, v: Vector2) -> Vector2:
	var p := _u.pos[i]
	var np := p + v
	if _map.is_land(np):
		_u.pos[i] = np
		return v
	if _map.is_land(Vector2(np.x, p.y)):
		_u.pos[i] = Vector2(np.x, p.y)
		return Vector2(v.x, 0.0)
	if _map.is_land(Vector2(p.x, np.y)):
		_u.pos[i] = Vector2(p.x, np.y)
		return Vector2(0.0, v.y)
	return Vector2.ZERO


func knockback(i: int, dt: float) -> Vector2:
	var u := _u
	if u.kb[i].length_squared() <= 1.0:
		return Vector2.ZERO
	var moved := step(i, u.kb[i] * dt)
	u.kb[i] *= maxf(0.0, 1.0 - 7.0 * dt)
	return moved


## Блукання біля дому, коли цілі нема.
func wander(i: int, dt: float) -> Vector2:
	var u := _u
	var p := u.pos[i]
	var to := u.goal[i] - p
	var d := to.length()
	if d > 5.0:
		if absf(to.x) > 1.0:
			u.face_left[i] = 1 if to.x < 0.0 else 0
		return step(i, to / d * _db.speed[u.utype[i]] * 0.35 * dt)
	u.wait[i] -= dt
	if u.wait[i] <= 0.0:
		u.wait[i] = randf_range(1.5, 4.0)
		var g := u.home[i] + Vector2(randf_range(-110.0, 110.0), randf_range(-80.0, 80.0))
		u.goal[i] = g if _map.is_land(g) else p
	return Vector2.ZERO
