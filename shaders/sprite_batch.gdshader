shader_type canvas_item;
// Батч спрайтів (MultiMesh). Дані інстансу:
//   INSTANCE_CUSTOM = (u0, v0, du, dv)   — область в атласі
//   COLOR           = (vel_x, vel_y, flags, alpha)
//     flags: біт0 = іде, біт1 = спалах від удару, біт2 = віддзеркалити, біт3 = гойдається (дерево)
// Симуляція крутиться з фіксованою частотою (20 Гц), а шейдер екстраполює
// позицію за швидкістю (since_tick), тому рух плавний при будь-якому FPS.

uniform float since_tick = 0.0;

varying vec2 v_fa;

void vertex() {
	// розмір спрайта береться з матриці інстансу (вона вже містить масштаб)
	vec2 size = vec2(length(MODEL_MATRIX[0].xy), length(MODEL_MATRIX[1].xy));
	int f = int(COLOR.z + 0.5);
	bool moving = (f & 1) != 0;
	bool flash = (f & 2) != 0;
	bool flip = (f & 4) != 0;
	bool sway = (f & 8) != 0;
	float seed = MODEL_MATRIX[3].x * 0.37;
	vec2 off = COLOR.xy * since_tick;
	if (moving) {
		off.y -= abs(sin(TIME * 11.0 + seed)) * 2.0;
	}
	if (sway) {
		off.x += sin(TIME * 1.4 + MODEL_MATRIX[3].x * 0.05) * (0.5 - VERTEX.y) * 1.6;
	}
	VERTEX += off / size;
	// QuadMesh має UV.y зверху вгору відносно канвасу, тому перевертаємо по Y
	UV = INSTANCE_CUSTOM.xy + vec2(flip ? 1.0 - UV.x : UV.x, 1.0 - UV.y) * INSTANCE_CUSTOM.zw;
	v_fa = vec2(flash ? 1.0 : 0.0, COLOR.w);
	COLOR = vec4(1.0);
}

void fragment() {
	vec4 c = texture(TEXTURE, UV);
	COLOR = vec4(mix(c.rgb, vec3(1.0), v_fa.x * 0.7), c.a * v_fa.y);
}
