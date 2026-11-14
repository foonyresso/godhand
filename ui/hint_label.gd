class_name HintLabel
extends Label
## Підказка керування в лівому верхньому куті.

func _ready() -> void:
	text = "WASD / стрілки — камера   ·   колесо — зум   ·   ПКМ або СКМ — тягнути карту\nЛКМ — застосувати інструмент   ·   клавіші на кнопках внизу — вибір"
	add_theme_font_size_override("font_size", 14)
	add_theme_color_override("font_color", Color(0.82, 0.84, 0.92, 0.85))
	add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.9))
	add_theme_constant_override("outline_size", 4)
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	position = Vector2(14, 10)
