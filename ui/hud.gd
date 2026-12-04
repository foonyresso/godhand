class_name Hud
extends CanvasLayer
## Інтерфейс: збирає панелі. Кожна панель у своєму файлі.

func setup(ctx: GameContext) -> void:
	layer = 10
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var th := Theme.new()
	th.default_font_size = 18
	root.theme = th
	add_child(root)

	var toolbar := Toolbar.new()
	root.add_child(toolbar)
	toolbar.setup(ctx.tools)
	var counters := CountersPanel.new()
	root.add_child(counters)
	counters.setup(ctx)
	var colony := ColonyPanel.new()
	root.add_child(colony)
	colony.setup(ctx)
	root.add_child(HintLabel.new())
	var toast := ToastLabel.new()
	root.add_child(toast)
	toast.setup(ctx)
