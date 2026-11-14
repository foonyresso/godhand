class_name Hud
extends CanvasLayer
## Інтерфейс: панель інструментів, лічильники, підказка.

signal tool_selected(id: int)
signal clear_requested
signal crowd_requested

var _buttons: Array[Button] = []
var _blue: Label
var _red: Label
var _fps: Label
var _toast: Label
var _toast_t := 0.0
var _root: Control


func _ready() -> void:
	layer = 10
	_root = Control.new()
	_root.set_anchors_preset(Control.PRESET_FULL_RECT)
	_root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var th := Theme.new()
	th.default_font_size = 18
	_root.theme = th
	add_child(_root)

	# --- нижня панель ---
	var panel := PanelContainer.new()
	panel.add_theme_stylebox_override("panel", _box(Color(0.04, 0.05, 0.09, 0.85), Color(0.72, 0.58, 0.28), 2))
	panel.set_anchors_preset(Control.PRESET_CENTER_BOTTOM)
	panel.grow_horizontal = Control.GROW_DIRECTION_BOTH
	panel.grow_vertical = Control.GROW_DIRECTION_BEGIN
	panel.offset_bottom = -14
	_root.add_child(panel)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 8)
	panel.add_child(row)
	var group := ButtonGroup.new()
	var defs := [
		["1  Дім синіх", Cfg.faction_color(0)],
		["2  Дім червоних", Cfg.faction_color(1)],
		["3  Метеорит", Color("e8873a")],
	]
	for i in defs.size():
		var b := Button.new()
		b.text = defs[i][0]
		b.toggle_mode = true
		b.button_group = group
		b.focus_mode = Control.FOCUS_NONE
		_style_button(b, defs[i][1])
		var id := i
		b.toggled.connect(func(on: bool) -> void:
			if on:
				tool_selected.emit(id))
		row.add_child(b)
		_buttons.append(b)
	var sep := VSeparator.new()
	row.add_child(sep)
	var crowd := Button.new()
	crowd.text = "T  Тест: натовп"
	crowd.focus_mode = Control.FOCUS_NONE
	_style_button(crowd, Color("8a8f9c"))
	crowd.pressed.connect(func() -> void: crowd_requested.emit())
	row.add_child(crowd)
	var clear := Button.new()
	clear.text = "R  Очистити"
	clear.focus_mode = Control.FOCUS_NONE
	_style_button(clear, Color("8a8f9c"))
	clear.pressed.connect(func() -> void: clear_requested.emit())
	row.add_child(clear)
	_buttons[0].button_pressed = true

	# --- лічильники ---
	var cp := PanelContainer.new()
	cp.add_theme_stylebox_override("panel", _box(Color(0.04, 0.05, 0.09, 0.8), Color(0.72, 0.58, 0.28), 2))
	cp.set_anchors_preset(Control.PRESET_TOP_RIGHT)
	cp.grow_horizontal = Control.GROW_DIRECTION_BEGIN
	cp.offset_top = 12
	cp.offset_right = -12
	_root.add_child(cp)
	var crow := HBoxContainer.new()
	crow.add_theme_constant_override("separation", 18)
	cp.add_child(crow)
	_blue = Label.new()
	_blue.add_theme_color_override("font_color", Cfg.faction_color(0).lightened(0.3))
	_red = Label.new()
	_red.add_theme_color_override("font_color", Cfg.faction_color(1).lightened(0.3))
	_fps = Label.new()
	_fps.add_theme_color_override("font_color", Color(0.7, 0.72, 0.8))
	crow.add_child(_blue)
	crow.add_child(_red)
	crow.add_child(_fps)

	# --- підказка ---
	var hint := Label.new()
	hint.text = "WASD / стрілки — камера   ·   колесо — зум   ·   ПКМ або СКМ — тягнути карту\nЛКМ — застосувати інструмент   ·   1 / 2 / 3 — вибір"
	hint.add_theme_font_size_override("font_size", 14)
	hint.add_theme_color_override("font_color", Color(0.82, 0.84, 0.92, 0.85))
	hint.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.9))
	hint.add_theme_constant_override("outline_size", 4)
	hint.mouse_filter = Control.MOUSE_FILTER_IGNORE
	hint.position = Vector2(14, 10)
	_root.add_child(hint)

	# --- тост ---
	_toast = Label.new()
	_toast.add_theme_color_override("font_color", Color(1.0, 0.7, 0.6))
	_toast.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.9))
	_toast.add_theme_constant_override("outline_size", 5)
	_toast.set_anchors_preset(Control.PRESET_CENTER_TOP)
	_toast.grow_horizontal = Control.GROW_DIRECTION_BOTH
	_toast.offset_top = 70
	_toast.modulate.a = 0.0
	_toast.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_root.add_child(_toast)


func _process(dt: float) -> void:
	if _toast_t > 0.0:
		_toast_t -= dt
		_toast.modulate.a = clampf(_toast_t / 0.4, 0.0, 1.0)


func select_tool(id: int) -> void:
	_buttons[id].button_pressed = true


func set_counts(blue: int, red: int, fps: int) -> void:
	_blue.text = "Сині: %d" % blue
	_red.text = "Червоні: %d" % red
	_fps.text = "%d FPS" % fps


func toast(text: String) -> void:
	_toast.text = text
	_toast_t = 1.6
	_toast.modulate.a = 1.0


func pointer_over_ui() -> bool:
	return get_viewport().gui_get_hovered_control() != null


func _box(bg: Color, border: Color, bw: int) -> StyleBoxFlat:
	var s := StyleBoxFlat.new()
	s.bg_color = bg
	s.border_color = border
	s.set_border_width_all(bw)
	s.set_corner_radius_all(3)
	s.set_content_margin_all(8)
	return s


func _style_button(b: Button, accent: Color) -> void:
	var normal := _box(Color(0.09, 0.1, 0.16, 0.95), accent.darkened(0.45), 2)
	var hover := _box(Color(0.14, 0.16, 0.24, 0.95), accent, 2)
	var pressed := _box(accent.darkened(0.55), accent.lightened(0.2), 3)
	b.add_theme_stylebox_override("normal", normal)
	b.add_theme_stylebox_override("hover", hover)
	b.add_theme_stylebox_override("pressed", pressed)
	b.add_theme_stylebox_override("hover_pressed", pressed)
	b.add_theme_color_override("font_color", Color(0.9, 0.9, 0.95))
	b.add_theme_color_override("font_pressed_color", Color(1, 1, 1))
	b.add_theme_color_override("font_hover_color", Color(1, 1, 1))
