shader_type canvas_item;
// Туман, що пливе по світу, + віньєтка й серпанок на горизонті.

uniform vec2 cam_pos = vec2(0.0);
uniform float zoom = 1.0;
uniform vec2 view_size = vec2(1280.0, 720.0);
uniform vec4 fog_color : source_color = vec4(0.52, 0.62, 0.80, 1.0);
uniform float density = 0.34;

float hash(vec2 p) {
	return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
			mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
	float v = 0.0;
	float a = 0.5;
	for (int i = 0; i < 4; i++) {
		v += a * noise(p);
		p *= 2.0;
		a *= 0.5;
	}
	return v;
}

void fragment() {
	vec2 uv = SCREEN_UV;
	vec2 w = (uv - 0.5) * view_size / zoom + cam_pos;
	w = floor(w / 6.0) * 6.0;  // піксельний туман
	float f1 = fbm(w * 0.0011 + vec2(TIME * 0.012, TIME * 0.004));
	float f2 = fbm(w * 0.0023 - vec2(TIME * 0.02, 0.0) + 7.0);
	float f = smoothstep(0.38, 0.85, f1 * 0.65 + f2 * 0.45);
	float vig = smoothstep(0.38, 1.0, length((uv - 0.5) * vec2(1.15, 1.45)));
	float haze = smoothstep(0.40, 0.0, uv.y) * 0.28;
	vec3 col = mix(fog_color.rgb, vec3(0.015, 0.025, 0.07), clamp(vig * 1.2, 0.0, 1.0));
	float a = clamp(f * density + vig * 0.55 + haze, 0.0, 0.88);
	COLOR = vec4(col, a);
}
