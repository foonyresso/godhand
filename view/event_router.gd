class_name EventRouter
extends RefCounted
## Забирає події симуляції (`SimEvents`) і перетворює їх на сигнали `EventBus`.
## Тут же обмеження кількості дрібних ефектів за тік, щоб бій не заливав екран.

const MAX_HIT_FX := 10
const MAX_DEATH_FX := 6

var _sim: SimWorld
var _bus: EventBus


func _init(sim: SimWorld, bus: EventBus) -> void:
	_sim = sim
	_bus = bus


func route() -> void:
	var hits := 0
	var deaths := 0
	for e in _sim.events.list:
		var w := Vector2(e[1], e[2])
		match int(e[0]):
			SimEvents.Type.HIT:
				if hits < MAX_HIT_FX:
					hits += 1
					_bus.unit_hit.emit(w)
			SimEvents.Type.DEATH:
				if deaths < MAX_DEATH_FX:
					deaths += 1
					_bus.unit_died.emit(w)
			SimEvents.Type.SPAWN:
				_bus.unit_spawned.emit(w, int(e[3]))
			SimEvents.Type.MISS:
				_bus.arrow_missed.emit(w)
			SimEvents.Type.HOUSE_DEAD:
				_bus.house_destroyed.emit(w)
			SimEvents.Type.TREE_BURN:
				_bus.tree_burned.emit(w)
	_sim.events.list.clear()
