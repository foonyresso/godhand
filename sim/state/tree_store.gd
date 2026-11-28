class_name TreeStore
extends RefCounted
## Дерева на карті (статичні, але знищувані).

var pos := PackedVector2Array()
var alive := PackedByteArray()
var variant := PackedByteArray()


func set_trees(positions: PackedVector2Array, variants: PackedByteArray) -> void:
	pos = positions
	variant = variants
	alive.resize(positions.size())
	alive.fill(1)


func size() -> int:
	return pos.size()
