class_name SimEvents
extends RefCounted
## Черга подій симуляції для візуалу: [тип, x, y, додатково].
## Симуляція лише пише, `EventRouter` (view/) забирає й очищає.

enum Type { HIT, DEATH, SPAWN, HOUSE_DEAD, TREE_BURN, MISS }

const MAX_EVENTS := 400

var list: Array = []


func push(t: int, x: float, y: float, extra: float = 0.0) -> void:
	if list.size() < MAX_EVENTS:
		list.append([t, x, y, extra])
