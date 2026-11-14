class_name Terrain
extends RefCounted
## Фасад генерації світу: рельєф + дерева.

var image: Image
var land := PackedByteArray()
var island_center := Vector2.ZERO
var forest_center := Vector2.ZERO
var tree_pos := PackedVector2Array()
var tree_variant := PackedByteArray()


func generate(seed_value: int = 7) -> void:
	var gen := TerrainGen.new()
	gen.generate(seed_value)
	image = gen.image
	land = gen.land
	island_center = gen.island_center
	forest_center = gen.forest_center
	var planter := TreePlanter.new()
	planter.plant(land, island_center, forest_center, seed_value)
	tree_pos = planter.tree_pos
	tree_variant = planter.tree_variant
