class_name ColonySystem
extends RefCounted
## Безкінечне виживання колонії (фракція 0): внутрішньоігровий календар,
## вартість поселення («багатство», як у RimWorld) і рахунок днів.
## Гра НЕ закінчується перемогою. «Вижити N днів» лише відмітка завдання карти.
## Багатство дає множитель загрози `threat_scale()`: гачок, щоб нападники
## ставали сильнішими (поки нападників нема, його нічого не читає).

const COLONY := 0
const DAY_SECONDS := 20.0        # скільки секунд симуляції триває один день
const DAYS_IN_MONTH := 30
const MONTHS_IN_YEAR := 12
const MAP_GOAL_DAYS := 30        # мінімальне завдання карти: прожити стільки днів
const HOUSE_VALUE := 300.0
const UNIT_BASE_VALUE := 20.0    # + максимальне HP юніта
const WEALTH_STEP := 0.5         # як часто перераховувати багатство, с
const THREAT_WEALTH := 4000.0    # багатство, при якому загроза зростає на 1.0

var days := 0                    # прожито повних днів
var wealth := 0.0
var alive := true                # колонія ще існує
var goal_done := false           # завдання карти виконано (гра триває)
var goal_just_done := false      # прапорець для UI: показати повідомлення
var died_just_now := false       # прапорець для UI
var best_days := 0               # рекорд (завантажує Main)
var best_wealth := 0.0
var record_dirty := false        # UI має зберегти рекорд

var _u: UnitStore
var _h: HouseStore
var _db: UnitDb
var _t := 0.0                    # секунд у поточному дні
var _wt := 0.0


func _init(units: UnitStore, houses: HouseStore, db: UnitDb) -> void:
	_u = units
	_h = houses
	_db = db


func update(dt: float) -> void:
	_wt -= dt
	if _wt <= 0.0:
		_wt = WEALTH_STEP
		wealth = _calc_wealth()
		_check_alive()
		if wealth > best_wealth:
			best_wealth = wealth
			record_dirty = true
	if not alive:
		return
	_t += dt
	while _t >= DAY_SECONDS:
		_t -= DAY_SECONDS
		days += 1
		if days > best_days:
			best_days = days
			record_dirty = true
		if not goal_done and days >= MAP_GOAL_DAYS:
			goal_done = true
			goal_just_done = true


## Повертає колонію до початку (після «Очистити все»).
func reset() -> void:
	days = 0
	wealth = 0.0
	alive = true
	_started = false
	goal_done = false
	_t = 0.0
	_wt = 0.0


## Множитель сили нападників: 1.0 на старті, росте разом із багатством.
func threat_scale() -> float:
	return 1.0 + wealth / THREAT_WEALTH


## Рік / місяць / день, лічба з 1.
func year() -> int:
	return days / (DAYS_IN_MONTH * MONTHS_IN_YEAR) + 1


func month() -> int:
	return (days / DAYS_IN_MONTH) % MONTHS_IN_YEAR + 1


func day() -> int:
	return days % DAYS_IN_MONTH + 1


func _calc_wealth() -> float:
	var w := 0.0
	for i in _h.size():
		if _h.alive[i] and _h.fac[i] == COLONY:
			w += HOUSE_VALUE
	var u := _u
	for i in u.hi:
		if u.alive[i] == UnitStore.ALIVE and u.fac[i] == COLONY:
			w += UNIT_BASE_VALUE + _db.max_hp[u.utype[i]]
	return w


func _check_alive() -> void:
	var any := _u.count[COLONY] > 0
	if not any:
		for i in _h.size():
			if _h.alive[i] and _h.fac[i] == COLONY:
				any = true
				break
	# колонія «ще не заснована»: рахунок іде лише коли вона вже була
	if alive and not any and _started:
		alive = false
		died_just_now = true
		record_dirty = true
	if any:
		_started = true


var _started := false
