class_name SpatialGrid
extends RefCounted
## Рівномірна сітка (CSR-формат) для швидкого пошуку найближчого юніта.
## Без вузлів і без рендера: лише масиви, легко переноситься в Rust.

var cell := 64.0
var cols := 1
var rows := 1
var start := PackedInt32Array()   # cols*rows+1 зміщень
var items := PackedInt32Array()   # слоти юнітів, згруповані по клітинках
var _cursor := PackedInt32Array()

# Результат останнього nearest()
var best_id := -1
var best_d2 := 0.0


func setup(world_size: Vector2, cell_size: float) -> void:
	cell = cell_size
	cols = int(ceil(world_size.x / cell)) + 1
	rows = int(ceil(world_size.y / cell)) + 1
	start.resize(cols * rows + 1)
	_cursor.resize(cols * rows + 1)


## ids[off..off+n) — слоти юнітів, pos — позиції всіх слотів.
func rebuild(pos: PackedVector2Array, ids: PackedInt32Array, off: int, n: int) -> void:
	var cells := cols * rows
	start.fill(0)
	if items.size() < n:
		items.resize(maxi(n, items.size() * 2))
	for k in n:
		var p := pos[ids[off + k]]
		var c := clampi(int(p.y / cell), 0, rows - 1) * cols + clampi(int(p.x / cell), 0, cols - 1)
		start[c + 1] += 1
	for c in cells:
		start[c + 1] += start[c]
	for c in cells:
		_cursor[c] = start[c]
	for k in n:
		var id := ids[off + k]
		var p := pos[id]
		var c := clampi(int(p.y / cell), 0, rows - 1) * cols + clampi(int(p.x / cell), 0, cols - 1)
		items[_cursor[c]] = id
		_cursor[c] += 1


## Найближчий елемент у радіусі max_r. Результат у best_id / best_d2 (-1 якщо нікого).
func nearest(p: Vector2, max_r: float, pos: PackedVector2Array) -> int:
	best_id = -1
	best_d2 = max_r * max_r
	var cx := clampi(int(p.x / cell), 0, cols - 1)
	var cy := clampi(int(p.y / cell), 0, rows - 1)
	var max_ring := int(ceil(max_r / cell))
	for ring in range(0, max_ring + 1):
		if best_id != -1:
			var reach := (ring - 1) * cell
			if reach > 0.0 and reach * reach > best_d2:
				break
		if ring == 0:
			_scan(cx, cy, p, pos)
			continue
		var x0 := cx - ring
		var x1 := cx + ring
		var y0 := cy - ring
		var y1 := cy + ring
		for x in range(maxi(x0, 0), mini(x1, cols - 1) + 1):
			if y0 >= 0:
				_scan(x, y0, p, pos)
			if y1 < rows:
				_scan(x, y1, p, pos)
		for y in range(maxi(y0 + 1, 0), mini(y1 - 1, rows - 1) + 1):
			if x0 >= 0:
				_scan(x0, y, p, pos)
			if x1 < cols:
				_scan(x1, y, p, pos)
	return best_id


func _scan(cx: int, cy: int, p: Vector2, pos: PackedVector2Array) -> void:
	var c := cy * cols + cx
	for k in range(start[c], start[c + 1]):
		var id := items[k]
		var d2 := p.distance_squared_to(pos[id])
		if d2 < best_d2:
			best_d2 = d2
			best_id = id
