class_name GameTool
extends RefCounted
## Базовий клас інструмента гравця (будівництво, "рука божа", налагодження).
## Новий інструмент = новий файл-нащадок + один рядок у `ContentRegistry.make_tools()`.
## UI-кнопка, гаряча клавіша й курсор підхоплюються автоматично.

var id: StringName = &"tool"
var label := "Інструмент"
var hotkey: Key = KEY_NONE
var accent := Color(0.6, 0.6, 0.7)
var instant := false          # true: спрацьовує одразу по кнопці/клавіші, без вибору й кліку по карті


## Спрацювання: клік по карті (wpos — світова позиція) або миттєве натискання (instant).
func use(_ctx: GameContext, _wpos: Vector2) -> void:
	pass


## Малює підказку під курсором. `canvas` — вузол, у якому йде малювання (екранні координати).
func draw_cursor(_canvas: CanvasItem, _ctx: GameContext, _wpos: Vector2) -> void:
	pass
