class_name DamageSystem
extends RefCounted
## Єдине місце, де юніти й будинки отримують шкоду та помирають.

const DEATH_TIME := 1.2

var _u: UnitStore
var _h: HouseStore
var _ev: SimEvents


func _init(units: UnitStore, houses: HouseStore, events: SimEvents) -> void:
	_u = units
	_h = houses
	_ev = events


func damage_unit(i: int, amount: float, from: Vector2) -> void:
	var u := _u
	if u.alive[i] != UnitStore.ALIVE:
		return
	u.hp[i] -= amount
	u.flash[i] = 0.12
	var d := u.pos[i] - from
	if d.length_squared() > 0.01:
		u.kb[i] += d.normalized() * 35.0
	_ev.push(SimEvents.Type.HIT, u.pos[i].x, u.pos[i].y)
	if u.hp[i] <= 0.0:
		u.alive[i] = UnitStore.DYING
		u.dying[i] = DEATH_TIME
		u.vel[i] = Vector2.ZERO
		u.count[u.fac[i]] -= 1
		_ev.push(SimEvents.Type.DEATH, u.pos[i].x, u.pos[i].y)


func damage_house(h: int, amount: float) -> void:
	if not _h.alive[h]:
		return
	_h.hp[h] -= amount
	_h.flash[h] = 0.12
	if _h.hp[h] <= 0.0:
		_h.alive[h] = false
		_ev.push(SimEvents.Type.HOUSE_DEAD, _h.pos[h].x, _h.pos[h].y)
