class_name HouseStore
extends RefCounted
## Дані будинків. Будинки не переиспользують ідентифікатори (id = індекс).

const HP := 500.0

var alive: Array[bool] = []
var fac: Array[int] = []
var pos: Array[Vector2] = []
var hp: Array[float] = []
var timer: Array[float] = []
var flash: Array[float] = []


func add(f: int, p: Vector2) -> int:
	alive.append(true)
	fac.append(f)
	pos.append(p)
	hp.append(HP)
	timer.append(1.0)
	flash.append(0.0)
	return alive.size() - 1


func size() -> int:
	return alive.size()


func clear() -> void:
	alive.clear()
	fac.clear()
	pos.clear()
	hp.clear()
	timer.clear()
	flash.clear()
