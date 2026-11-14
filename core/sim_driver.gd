class_name SimDriver
extends Node
## Веде симуляцію з фіксованим кроком (20 Гц), незалежно від FPS.
## Після кожного тіку просить візуал перебудуватись, кожен кадр передає "час від тіку".

var _sim: SimWorld
var _view: SimView
var _acc := 0.0


func setup(ctx: GameContext, view: SimView) -> void:
	_sim = ctx.sim
	_view = view


func _process(dt: float) -> void:
	if _sim == null:
		return
	_acc = minf(_acc + dt, 0.25)
	var ticked := false
	while _acc >= Cfg.SIM_TICK:
		_sim.tick(Cfg.SIM_TICK)
		_acc -= Cfg.SIM_TICK
		ticked = true
	if ticked:
		_view.rebuild()
	_view.frame(_acc)
