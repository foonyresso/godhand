class_name AttackSystem
extends RefCounted
## Удар/постріл. Починається анімацією, а сама шкода/стріла настає через
## `hit_delay` типу юніта, щоб збігатися з моментом замаху.

const HOUSE_RADIUS := 28.0
const UNIT_RADIUS := 6.0

var _u: UnitStore
var _h: HouseStore
var _db: UnitDb
var _dmg: DamageSystem
var _proj: ProjectileSystem


func _init(units: UnitStore, houses: HouseStore, db: UnitDb, damage: DamageSystem, proj: ProjectileSystem) -> void:
	_u = units
	_h = houses
	_db = db
	_dmg = damage
	_proj = proj


func start(i: int) -> void:
	var t := _u.utype[i]
	_u.cd[i] = _db.cooldown[t]
	_u.atk_t[i] = 0.0
	_u.atk_pend[i] = _db.hit_delay[t]


## Момент влучання/пострілу.
func execute(i: int) -> void:
	var u := _u
	if u.alive[i] != UnitStore.ALIVE:
		return
	var tt := u.tgt_type[i]
	var tp := Vector2.ZERO
	if tt == UnitStore.T_UNIT:
		var j := u.tgt_id[i]
		if not u.is_live(j, u.tgt_gen[i]):
			return
		tp = u.pos[j]
	elif tt == UnitStore.T_HOUSE:
		if not _h.alive[u.tgt_id[i]]:
			return
		tp = _h.pos[u.tgt_id[i]]
	else:
		return
	var t := u.utype[i]
	var dmg: float = _db.damage[t] * randf_range(0.85, 1.15)
	if _db.ranged[t] == 1:
		_proj.fire(u.pos[i], tp, dmg, tt, u.tgt_id[i], u.tgt_gen[i])
		return
	var reach: float = _db.reach[t] + (HOUSE_RADIUS if tt == UnitStore.T_HOUSE else UNIT_RADIUS) + 8.0
	if u.pos[i].distance_to(tp) > reach:
		return   # ворог встиг відійти
	if tt == UnitStore.T_UNIT:
		_dmg.damage_unit(u.tgt_id[i], dmg, u.pos[i])
	else:
		_dmg.damage_house(u.tgt_id[i], dmg * 1.5)
