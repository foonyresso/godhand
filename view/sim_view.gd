class_name SimView
extends Node2D
## Візуал симуляції (тонкий оркестратор). Лише ЧИТАЄ дані SimWorld.
## Дочірні вузли: BatchView (юніти/дерева/будинки), ArrowView (стріли), HouseLights.
## Події симуляції йдуть через EventRouter -> EventBus -> модулі ефектів.

var _batch: BatchView
var _arrows: ArrowView
var _lights: HouseLights
var _router: EventRouter


func setup(ctx: GameContext) -> void:
	_batch = BatchView.new()
	_arrows = ArrowView.new()
	_lights = HouseLights.new()
	add_child(_batch)
	add_child(_arrows)
	add_child(_lights)
	_batch.setup(ctx)
	_arrows.setup(ctx)
	_lights.setup(ctx)
	_router = EventRouter.new(ctx.sim, ctx.bus)
	rebuild()


## Раз на тік симуляції.
func rebuild() -> void:
	_batch.rebuild()
	_lights.sync()
	_router.route()


## Раз на кадр; since_tick — час від останнього тіку.
func frame(since_tick: float) -> void:
	_batch.frame(since_tick)
	_arrows.frame(since_tick)
