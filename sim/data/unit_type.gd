class_name UnitType
extends Resource
## Опис типу юніта (дані, без коду). Новий юніт = новий `.tres` у `content/units/`
## + рядок у `content/content_registry.gd` + спрайти частин тіла (див. view/art/units/).

@export var id: StringName = &"unit"
@export var display_name := "Юніт"
@export var art_id: StringName = &"swordsman"   # ключ у ContentRegistry.unit_art()
@export var anim_set := 0                       # риг шейдера: 0 ближній бій, 1 лук
@export var spawn_weight := 1.0                 # вага при випадковому спавні з дому

@export_group("Характеристики")
@export var max_hp := 50.0
@export var damage := 10.0
@export var cooldown := 1.0
@export var speed := 50.0
@export var sight := 200.0

@export_group("Атака")
@export var ranged := false
@export var reach := 16.0           # відстань удару (ближній бій)
@export var shoot_range := 0.0      # дальність пострілу (дальній бій)
@export var keep_away := 0.0        # лучник відступає, якщо ворог ближче

@export_group("Анімація атаки")
@export var attack_anim := 0.55     # тривалість анімації, с
@export var hit_delay := 0.24       # через скільки від початку влучає/стріляє
@export var attack_lock := 0.45     # скільки стоїть на місці під час удару
