class_name ColonyPanel
extends PanelContainer
## Угорі по центру: дата (рік/місяць/день), дні виживання з рекордом,
## вартість поселення, загроза й відмітка завдання карти.

var _ctx: GameContext
var _c: ColonySystem
var _label: Label
var _timer := 0.0


func setup(ctx: GameContext) -> void:
	_ctx = ctx
	_c = ctx.sim.colony
	add_theme_stylebox_override("panel", UiStyle.panel(0.8))
	anchor_left = 0.5
	anchor_right = 0.5
	grow_horizontal = Control.GROW_DIRECTION_BOTH
	offset_top = 12
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_label = Label.new()
	_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	add_child(_label)
	_refresh()


func _process(dt: float) -> void:
	if _c.goal_just_done:
		_c.goal_just_done = false
		_ctx.bus.toast_requested.emit("Завдання карти виконано! Виживання триває далі.")
	if _c.died_just_now:
		_c.died_just_now = false
		_ctx.bus.toast_requested.emit("Колонія загинула. Прожито днів: %d" % _c.days)
	if _c.record_dirty:
		_c.record_dirty = false
		RecordStore.save_from(_c)
	_timer -= dt
	if _timer > 0.0:
		return
	_timer = 0.25
	_refresh()


func _refresh() -> void:
	var c := _c
	var goal := "✓ виконано" if c.goal_done else "%d/%d днів" % [c.days, ColonySystem.MAP_GOAL_DAYS]
	var state := "" if c.alive else "  (колонія загинула)"
	_label.text = "Рік %d · Місяць %d · День %d%s\nДнів: %d (рекорд %d)   Багатство: %d (рекорд %d)\nЗагроза ×%.2f   Завдання карти: %s" % [
		c.year(), c.month(), c.day(), state,
		c.days, c.best_days, int(c.wealth), int(c.best_wealth),
		c.threat_scale(), goal]
