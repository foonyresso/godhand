class_name CountersPanel
extends PanelContainer
## Праворуч угорі: скільки живих юнітів у кожної фракції та FPS.

var _sim: SimWorld
var _labels: Array[Label] = []
var _fps: Label
var _timer := 0.0


func setup(ctx: GameContext) -> void:
	_sim = ctx.sim
	add_theme_stylebox_override("panel", UiStyle.panel(0.8))
	anchor_left = 1.0
	anchor_right = 1.0
	anchor_top = 0.0
	anchor_bottom = 0.0
	grow_horizontal = Control.GROW_DIRECTION_BEGIN
	offset_left = -12
	offset_right = -12
	offset_top = 12
	offset_bottom = 12
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 18)
	add_child(row)
	for f in Cfg.FACTION_COUNT:
		var l := Label.new()
		l.add_theme_color_override("font_color", Cfg.faction_color(f).lightened(0.3))
		row.add_child(l)
		_labels.append(l)
	_fps = Label.new()
	_fps.add_theme_color_override("font_color", Color(0.7, 0.72, 0.8))
	row.add_child(_fps)


func _process(dt: float) -> void:
	_timer -= dt
	if _timer > 0.0:
		return
	_timer = 0.25
	for f in _labels.size():
		_labels[f].text = "%s: %d" % [Cfg.faction_name(f), _sim.units.count[f]]
	_fps.text = "%d FPS" % int(Engine.get_frames_per_second())
