class_name YSort
extends RefCounted
## Сортування підрахунком за екранним Y ніг: O(n), для правильного перекриття
## юнітів, дерев і будинків в одному батчі.

var buckets_count := 1800
var _buckets := PackedInt32Array()


func _init(n_buckets: int = 1800) -> void:
	buckets_count = n_buckets
	_buckets.resize(n_buckets + 2)


## codes/keys[0..n) -> out[0..n) (відсортовані за keys, 0..buckets_count).
func sort(codes: PackedInt32Array, keys: PackedInt32Array, n: int, out: PackedInt32Array) -> void:
	_buckets.fill(0)
	for k in n:
		_buckets[keys[k] + 1] += 1
	for b in buckets_count + 1:
		_buckets[b + 1] += _buckets[b]
	for k in n:
		var key := keys[k]
		out[_buckets[key]] = codes[k]
		_buckets[key] += 1
