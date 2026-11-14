class_name BodyMesh
extends RefCounted
## Меш юніта: 8 чотирикутників (частини тіла). Кути 0..1 лежать у VERTEX,
## справжню геометрію частин рахує шейдер за VERTEX_ID (4 вершини на частину).

static func build() -> ArrayMesh:
	var verts := PackedVector2Array()
	var idx := PackedInt32Array()
	for part in SpriteIds.PARTS:
		var b := part * 4
		verts.append_array(PackedVector2Array([Vector2(0, 0), Vector2(1, 0), Vector2(1, 1), Vector2(0, 1)]))
		idx.append_array(PackedInt32Array([b, b + 1, b + 2, b, b + 2, b + 3]))
	var arrays := []
	arrays.resize(Mesh.ARRAY_MAX)
	arrays[Mesh.ARRAY_VERTEX] = verts
	arrays[Mesh.ARRAY_TEX_UV] = verts
	arrays[Mesh.ARRAY_INDEX] = idx
	var m := ArrayMesh.new()
	m.add_surface_from_arrays(Mesh.PRIMITIVE_TRIANGLES, arrays)
	return m
