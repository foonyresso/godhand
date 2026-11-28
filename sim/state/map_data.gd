class_name MapData
extends RefCounted
## Карта прохідності: 1 = суша, 0 = вода.

var land := PackedByteArray()
var map_w := 0
var map_h := 0
var px := 4.0
var world_size := Vector2.ZERO


func _init(p_land: PackedByteArray, p_w: int, p_h: int, p_px: float) -> void:
	land = p_land
	map_w = p_w
	map_h = p_h
	px = p_px
	world_size = Vector2(map_w * px, map_h * px)


func is_land(p: Vector2) -> bool:
	var tx := int(floorf(p.x / px))
	var ty := int(floorf(p.y / px))
	if tx < 0 or ty < 0 or tx >= map_w or ty >= map_h:
		return false
	return land[ty * map_w + tx] == 1
