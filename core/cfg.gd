class_name Cfg
extends RefCounted
## Глобальні константи та перетворення координат.
## Логіка гри працює у "світових" координатах (вид зверху),
## а на екран вони проєктуються з нахилом камери ~40° (Y стискається на TILT).

const TILT := 0.643            # sin(40°) — стискання по вертикалі
const MAP_W := 800             # розмір карти в "пікселях" рельєфу
const MAP_H := 600
const PX := 4.0                # скільки світових одиниць у одному пікселі рельєфу
const WORLD_SIZE := Vector2(3200.0, 2400.0)
const FACTION_COUNT := 2
const SPAWN_INTERVAL := 4.0    # раз на стільки секунд дім спавнить юніта
const MAX_UNITS_PER_FACTION := 1500
const SIM_TICK := 0.05         # крок симуляції (20 Гц)


static func to_screen(w: Vector2) -> Vector2:
	return Vector2(w.x, w.y * TILT)


static func to_world(s: Vector2) -> Vector2:
	return Vector2(s.x, s.y / TILT)


static func faction_color(f: int) -> Color:
	return Color("4a7fd0") if f == 0 else Color("c24545")


static func faction_name(f: int) -> String:
	return "Сині" if f == 0 else "Червоні"
