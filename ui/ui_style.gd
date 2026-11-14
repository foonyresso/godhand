class_name UiStyle
extends RefCounted
## Спільний стиль інтерфейсу: темні панелі із золотою рамкою.

const GOLD := Color(0.72, 0.58, 0.28)


static func box(bg: Color, border: Color, bw: int) -> StyleBoxFlat:
	var s := StyleBoxFlat.new()
	s.bg_color = bg
	s.border_color = border
	s.set_border_width_all(bw)
	s.set_corner_radius_all(3)
	s.set_content_margin_all(8)
	return s


static func panel(alpha: float = 0.85) -> StyleBoxFlat:
	return box(Color(0.04, 0.05, 0.09, alpha), GOLD, 2)


static func style_button(b: Button, accent: Color) -> void:
	var normal := box(Color(0.09, 0.1, 0.16, 0.95), accent.darkened(0.45), 2)
	var hover := box(Color(0.14, 0.16, 0.24, 0.95), accent, 2)
	var pressed := box(accent.darkened(0.55), accent.lightened(0.2), 3)
	b.add_theme_stylebox_override("normal", normal)
	b.add_theme_stylebox_override("hover", hover)
	b.add_theme_stylebox_override("pressed", pressed)
	b.add_theme_stylebox_override("hover_pressed", pressed)
	b.add_theme_color_override("font_color", Color(0.9, 0.9, 0.95))
	b.add_theme_color_override("font_pressed_color", Color(1, 1, 1))
	b.add_theme_color_override("font_hover_color", Color(1, 1, 1))
