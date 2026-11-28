class_name UnitStore
extends RefCounted
## Дані всіх юнітів у масивах (SoA). Жодної логіки, крім виділення слотів.
## Слот юніта переиспользується; `gen` захищає від застарілих посилань на ціль.

enum { FREE, ALIVE, DYING }                 # значення `alive`
enum { T_NONE, T_UNIT, T_HOUSE }            # значення `tgt_type`

var cap := 0
var hi := 0                                  # верхня межа використаних слотів
var alive := PackedByteArray()
var gen := PackedInt32Array()
var fac := PackedByteArray()
var utype := PackedInt32Array()              # індекс у UnitDb
var pos := PackedVector2Array()
var vel := PackedVector2Array()              # швидкість за останній тік (для візуалу)
var kb := PackedVector2Array()
var home := PackedVector2Array()
var goal := PackedVector2Array()
var hp := PackedFloat32Array()
var cd := PackedFloat32Array()
var flash := PackedFloat32Array()
var dying := PackedFloat32Array()
var wait := PackedFloat32Array()
var phase := PackedFloat32Array()            # випадкова фаза: кут підходу, зерно анімації
var face_left := PackedByteArray()
var atk_t := PackedFloat32Array()            # час від початку удару (для анімації)
var atk_pend := PackedFloat32Array()         # скільки лишилось до влучання (<0 — нема)
var tgt_type := PackedByteArray()
var tgt_id := PackedInt32Array()
var tgt_gen := PackedInt32Array()
var count: Array[int] = []                   # живих юнітів на фракцію
var _free := PackedInt32Array()


func _init() -> void:
	for f in Cfg.FACTION_COUNT:
		count.append(0)
	ensure(1024)


func alloc() -> int:
	if _free.size() > 0:
		var i := _free[_free.size() - 1]
		_free.resize(_free.size() - 1)
		return i
	if hi >= cap:
		ensure(cap * 2)
	hi += 1
	return hi - 1


func release(i: int) -> void:
	alive[i] = FREE
	_free.append(i)


func clear() -> void:
	for i in hi:
		alive[i] = FREE
	_free.clear()
	hi = 0
	for f in count.size():
		count[f] = 0


## Чи ціль (слот j, покоління g) ще жива.
func is_live(j: int, g: int) -> bool:
	return alive[j] == ALIVE and gen[j] == g


func ensure(n: int) -> void:
	if n <= cap:
		return
	cap = n
	alive.resize(n)
	gen.resize(n)
	fac.resize(n)
	utype.resize(n)
	pos.resize(n)
	vel.resize(n)
	kb.resize(n)
	home.resize(n)
	goal.resize(n)
	hp.resize(n)
	cd.resize(n)
	flash.resize(n)
	dying.resize(n)
	wait.resize(n)
	phase.resize(n)
	face_left.resize(n)
	atk_t.resize(n)
	atk_pend.resize(n)
	tgt_type.resize(n)
	tgt_id.resize(n)
	tgt_gen.resize(n)
