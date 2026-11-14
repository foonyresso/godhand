class_name ProjectileStore
extends RefCounted
## Снаряди в польоті (стріли). Видалення — swap-remove, порядок не важливий.

var n := 0
var from := PackedVector2Array()
var to := PackedVector2Array()
var t := PackedFloat32Array()
var dur := PackedFloat32Array()
var dmg := PackedFloat32Array()
var ttype := PackedByteArray()
var tid := PackedInt32Array()
var tgen := PackedInt32Array()


func _init() -> void:
	_ensure(512)


func add(p_from: Vector2, p_to: Vector2, p_dur: float, p_dmg: float, p_ttype: int, p_tid: int, p_tgen: int) -> void:
	_ensure(n + 1)
	from[n] = p_from
	to[n] = p_to
	t[n] = 0.0
	dur[n] = p_dur
	dmg[n] = p_dmg
	ttype[n] = p_ttype
	tid[n] = p_tid
	tgen[n] = p_tgen
	n += 1


func remove(k: int) -> void:
	n -= 1
	if k != n:
		from[k] = from[n]
		to[k] = to[n]
		t[k] = t[n]
		dur[k] = dur[n]
		dmg[k] = dmg[n]
		ttype[k] = ttype[n]
		tid[k] = tid[n]
		tgen[k] = tgen[n]


func clear() -> void:
	n = 0


func _ensure(want: int) -> void:
	if from.size() >= want:
		return
	var m := maxi(want, from.size() * 2)
	from.resize(m)
	to.resize(m)
	t.resize(m)
	dur.resize(m)
	dmg.resize(m)
	ttype.resize(m)
	tid.resize(m)
	tgen.resize(m)
