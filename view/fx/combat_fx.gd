class_name CombatFx
extends Node
## Дрібні ефекти бою за сигналами шини: іскри ударів, пил смерті, спалах появи.

var _fx: FxPool


func setup(ctx: GameContext) -> void:
	_fx = ctx.fx
	ctx.bus.unit_hit.connect(func(w: Vector2) -> void: _fx.spark(Cfg.to_screen(w) + Vector2(0, -14)))
	ctx.bus.unit_died.connect(func(w: Vector2) -> void: _fx.puff(Cfg.to_screen(w) + Vector2(0, -6)))
	ctx.bus.unit_spawned.connect(func(w: Vector2, _f: int) -> void: _fx.glow(Cfg.to_screen(w) + Vector2(0, -10)))
