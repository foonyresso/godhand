class_name UnitDb
extends RefCounted
## База типів юнітів у вигляді пласких масивів (швидкий доступ у гарячому циклі).
## Індекс типу = значення в `UnitStore.utype`.

var types: Array[UnitType] = []
var max_hp := PackedFloat32Array()
var damage := PackedFloat32Array()
var cooldown := PackedFloat32Array()
var speed := PackedFloat32Array()
var sight := PackedFloat32Array()
var reach := PackedFloat32Array()
var shoot_range := PackedFloat32Array()
var keep_away := PackedFloat32Array()
var attack_anim := PackedFloat32Array()
var hit_delay := PackedFloat32Array()
var attack_lock := PackedFloat32Array()
var ranged := PackedByteArray()
var _weights := PackedFloat32Array()
var _total_weight := 0.0


func _init(list: Array[UnitType]) -> void:
	types = list
	for t in list:
		max_hp.append(t.max_hp)
		damage.append(t.damage)
		cooldown.append(t.cooldown)
		speed.append(t.speed)
		sight.append(t.sight)
		reach.append(t.reach)
		shoot_range.append(t.shoot_range)
		keep_away.append(t.keep_away)
		attack_anim.append(t.attack_anim)
		hit_delay.append(t.hit_delay)
		attack_lock.append(t.attack_lock)
		ranged.append(1 if t.ranged else 0)
		_weights.append(t.spawn_weight)
		_total_weight += t.spawn_weight


func size() -> int:
	return types.size()


func index_of(id: StringName) -> int:
	for i in types.size():
		if types[i].id == id:
			return i
	return -1


## Випадковий тип за вагою спавну.
func pick_spawn_type() -> int:
	var r := randf() * _total_weight
	for i in _weights.size():
		r -= _weights[i]
		if r <= 0.0:
			return i
	return _weights.size() - 1
