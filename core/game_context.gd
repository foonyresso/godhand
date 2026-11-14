class_name GameContext
extends RefCounted
## "Рюкзак" посилань, який отримують модулі через `setup(ctx)`.
## Тут лише посилання, жодної логіки.

var sim: SimWorld
var db: UnitDb
var terrain: Terrain
var atlas: Atlas
var bus: EventBus
var tools: ToolController
var root: Node2D            # корінь гри (для позиції миші)
var fx: FxPool              # пул дрібних ефектів
var fx_root: Node2D         # шар ефектів (над сутностями), це той самий вузол, що й fx
var decals_root: Node2D     # шар декалів (кратери), під сутностями


func mouse_world() -> Vector2:
	return Cfg.to_world(root.get_global_mouse_position())
