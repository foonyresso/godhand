class_name Toolbar
extends PanelContainer
## Нижня панель: кнопки зі списку інструментів (`ToolController.tools`).
## Нічого не знає про конкретні інструменти.

var _buttons := {}      # GameTool -> Button
var _controller: ToolController


func setup(controller: ToolController) -> void:
	_controller = controller
	add_theme_stylebox_override("panel", UiStyle.panel())
	anchor_left = 0.5
	anchor_right = 0.5
	anchor_top = 1.0
	anchor_bottom = 1.0
	grow_horizontal = Control.GROW_DIRECTION_BOTH
	grow_vertical = Control.GROW_DIRECTION_BEGIN
	offset_left = 0
	offset_right = 0
	offset_top = -14
	offset_bottom = -14
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 8)
	add_child(row)
	var group := ButtonGroup.new()
	var separated := false
	for t in controller.tools:
		if t.instant and not separated:
			row.add_child(VSeparator.new())
			separated = true
		var b := Button.new()
		b.text = _caption(t)
		b.focus_mode = Control.FOCUS_NONE
		UiStyle.style_button(b, t.accent)
		if t.instant:
			b.pressed.connect(func() -> void: controller.select(t))
		else:
			b.toggle_mode = true
			b.button_group = group
			b.toggled.connect(func(on: bool) -> void:
				if on:
					controller.select(t))
		row.add_child(b)
		_buttons[t] = b
	controller.selected.connect(_on_selected)
	if controller.current != null:
		_on_selected(controller.current)


func _on_selected(t: GameTool) -> void:
	var b: Button = _buttons.get(t)
	if b != null and not b.button_pressed:
		b.set_pressed_no_signal(true)


func _caption(t: GameTool) -> String:
	if t.hotkey == KEY_NONE:
		return t.label
	return "%s  %s" % [OS.get_keycode_string(t.hotkey), t.label]
