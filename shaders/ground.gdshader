shader_type canvas_item;
// Рельєф: альфа 128 у текстурі = вода. Шейдер малює блиски й хвилі на воді.

float hash(vec2 p) {
	return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

void fragment() {
	vec4 c = texture(TEXTURE, UV);
	if (c.a < 0.99) {
		vec2 p = floor(UV * vec2(800.0, 600.0));
		float wave = sin(p.x * 0.35 + p.y * 0.8 + TIME * 0.9) * 0.5 + 0.5;
		c.rgb += vec3(0.01, 0.025, 0.035) * wave;
		float tw = floor(TIME * 1.5);
		float s = step(0.992, hash(p + tw * 17.0));
		c.rgb += vec3(0.30, 0.42, 0.50) * s;
		c.a = 1.0;
	}
	COLOR = c;
}
