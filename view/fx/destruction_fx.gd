class_name DestructionFx
extends Node
## Ефекти руйнування: вибух зруйнованого дому, дим від згорілого дерева.

func setup(ctx: GameContext) -> void:
	ctx.bus.house_destroyed.connect(func(w: Vector2) -> void: Explosion.spawn(ctx, w, 70.0, true, false))
	ctx.bus.tree_burned.connect(func(w: Vector2) -> void: ctx.fx.puff(Cfg.to_screen(w) + Vector2(0, -16)))
