class_name BlastSystem
extends RefCounted
## Вибух по площі: шкода юнітам і будинкам, відкидання, знищення дерев.
## Універсальний: будь-яка "рука божа" може викликати `blast()`.

var _u: UnitStore
var _h: HouseStore
var _trees: TreeStore
var _dmg: DamageSystem
var _ev: SimEvents


func _init(units: UnitStore, houses: HouseStore, trees: TreeStore, damage: DamageSystem, events: SimEvents) -> void:
	_u = units
	_h = houses
	_trees = trees
	_dmg = damage
	_ev = events


func blast(w: Vector2, r: float) -> void:
	var u := _u
	for i in u.hi:
		if u.alive[i] != UnitStore.ALIVE:
			continue
		var d := u.pos[i].distance_to(w)
		if d >= r:
			continue
		var k := 1.0 - d / r
		var dir := (u.pos[i] - w).normalized() if d > 0.5 else Vector2.RIGHT.rotated(u.phase[i])
		u.kb[i] += dir * (140.0 + 300.0 * k)
		_dmg.damage_unit(i, lerpf(35.0, 160.0, k), w)
	for h in _h.size():
		if not _h.alive[h]:
			continue
		var d := _h.pos[h].distance_to(w)
		if d < r + AttackSystem.HOUSE_RADIUS * 0.5:
			_dmg.damage_house(h, lerpf(80.0, 400.0, clampf(1.0 - d / r, 0.0, 1.0)))
	for t in _trees.size():
		if _trees.alive[t] == 1 and _trees.pos[t].distance_to(w) < r * 0.85:
			_trees.alive[t] = 0
			_ev.push(SimEvents.Type.TREE_BURN, _trees.pos[t].x, _trees.pos[t].y)
