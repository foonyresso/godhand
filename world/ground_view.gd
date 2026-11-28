class_name GroundView
extends Sprite2D
## Малює рельєф на землі (текстура + шейдер води).

func setup(ctx: GameContext) -> void:
	texture = ImageTexture.create_from_image(ctx.terrain.image)
	centered = false
	scale = Vector2(Cfg.PX, Cfg.PX * Cfg.TILT)
	var m := ShaderMaterial.new()
	m.shader = load("res://shaders/ground.gdshader")
	material = m
