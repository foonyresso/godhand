class_name ContentRegistry
extends RefCounted
## ЄДИНЕ місце, де реєструється контент гри: юніти, їхній арт, інструменти.
## Щоб додати юніта чи силу, правте лише цей файл + створюйте нові файли.

const UNIT_FILES: Array[String] = [
	"res://content/units/swordsman.tres",
	"res://content/units/archer.tres",
]

# art_id -> скрипт зі `static func build(main: Color) -> Array[Image]`
const UNIT_ART := {
	&"swordsman": preload("res://view/art/units/art_swordsman.gd"),
	&"archer": preload("res://view/art/units/art_archer.gd"),
}


static func unit_types() -> Array[UnitType]:
	var out: Array[UnitType] = []
	for path in UNIT_FILES:
		out.append(load(path) as UnitType)
	return out


static func make_unit_db() -> UnitDb:
	return UnitDb.new(unit_types())


static func unit_art(art_id: StringName) -> Script:
	return UNIT_ART[art_id]


## Інструменти гравця в порядку на панелі (гарячі клавіші задає сам інструмент).
static func make_tools() -> Array[GameTool]:
	var out: Array[GameTool] = []
	out.append(BuildHouseTool.new(0))
	out.append(BuildHouseTool.new(1))
	out.append(MeteorTool.new())
	out.append(SpawnCrowdTool.new())
	out.append(ClearAllTool.new())
	return out
