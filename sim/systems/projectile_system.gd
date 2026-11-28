class_name ProjectileSystem
extends RefCounted
## Стріли: вилітають у задану точку, влучають, якщо ціль ще поруч.

const ARROW_SPEED := 280.0
const HIT_RADIUS := 16.0

var _u: UnitStore
var _h: HouseStore
var _p: ProjectileStore
var _dmg: DamageSystem
var _ev: SimEvents


func _init(units: UnitStore, houses: HouseStore, projectiles: ProjectileStore, damage: DamageSystem, events: SimEvents) -> void:
	_u = units
	_h = houses
	_p = projectiles
	_dmg = damage
	_ev = events


func fire(from: Vector2, to: Vector2, damage: float, ttype: int, tid: int, tgen: int) -> void:
	var dur := maxf(0.25, from.distance_to(to) / ARROW_SPEED)
	_p.add(from, to, dur, damage, ttype, tid, tgen)


func update(dt: float) -> void:
	var p := _p
	var u := _u
	var n := 0
	while n < p.n:
		p.t[n] += dt
		if p.t[n] < p.dur[n]:
			n += 1
			continue
		var land := p.to[n]
		var hit := false
		if p.ttype[n] == UnitStore.T_UNIT:
			var j := p.tid[n]
			if u.is_live(j, p.tgen[n]) and u.pos[j].distance_to(land) < HIT_RADIUS:
				_dmg.damage_unit(j, p.dmg[n], p.from[n])
				hit = true
		elif p.ttype[n] == UnitStore.T_HOUSE:
			if _h.alive[p.tid[n]]:
				_dmg.damage_house(p.tid[n], p.dmg[n])
				hit = true
		if not hit:
			_ev.push(SimEvents.Type.MISS, land.x, land.y)
		p.remove(n)
