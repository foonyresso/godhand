shader_type canvas_item;
// Анімований батч: один інстанс MultiMesh = один юніт (або дерево/будинок).
// Меш має 8 чотирикутників (частини тіла). Скелетну анімацію рахує ЦЕЙ шейдер
// на відеокарті з часу й стану, тому на CPU немає ні вузлів, ні кісток на юніта.
//
// Дані інстансу:
//   INSTANCE_CUSTOM = (варіант, t, зерно, 0)
//       варіант 0..15 = тип*кількість_фракцій+фракція (юніт), 100+N = статичний спрайт (дерево/будинок)
//       t = час від початку удару (атака) або прогрес смерті 0..1
//   COLOR = (vel_x, vel_y, прапорці, прозорість)
//       прапорці: 1 іде, 2 спалах, 4 віддзеркалити, 8 гойдається (дерево), 16 б'є, 32 помирає
//
// Частини: 0 рука-зад, 1 нога-зад, 2 нога-перед, 3 торс, 4 голова, 5 рука-перед, 6 зброя, 7 ефект
// (мечник: дуга змаху, лучник: наклáдена стріла). Порядок = порядок малювання.

uniform float since_tick = 0.0;
uniform vec2 atlas_px = vec2(256.0, 128.0);
uniform vec4 part_uv[128];       // [варіант*8+частина] = (u, v, w, h) в атласі
uniform vec4 static_uv[16];      // 0..2 дерева, 3.. будинки фракцій
uniform float variant_anim[16];  // риг анімації варіанта: 0 ближній бій, 1 лук

varying vec2 v_fa;           // (спалах, прозорість)

const float DEATH_TIME = 1.2;
const float TAU_F = 6.2831853;

vec2 rot(vec2 p, float a) {
	float c = cos(a);
	float s = sin(a);
	return vec2(p.x * c - p.y * s, p.x * s + p.y * c);
}

float ease_out(float x) {
	return 1.0 - (1.0 - x) * (1.0 - x);
}

float ease_in(float x) {
	return x * x;
}

void vertex() {
	int part = VERTEX_ID / 4;
	vec2 corner = VERTEX;                 // кут чотирикутника 0..1 (задано в меші)
	vec4 cd = INSTANCE_CUSTOM;
	int variant = int(cd.x + 0.5);
	int f = int(COLOR.z + 0.5);
	bool moving = (f & 1) != 0;
	bool flash = (f & 2) != 0;
	bool flip = (f & 4) != 0;
	bool sway = (f & 8) != 0;
	bool attack = (f & 16) != 0;
	bool dead = (f & 32) != 0;
	float scale = length(MODEL_MATRIX[0].xy);
	float seed = cd.z;
	float alpha = COLOR.w;
	vec2 pos = vec2(0.0);
	vec4 uvr = vec4(0.0);
	vec2 off = COLOR.xy * since_tick;     // екстраполяція руху між тіками

	if (variant >= 100) {
		// ---- статичний спрайт: тільки "частина 0" на весь розмір ----
		if (part == 0) {
			vec4 r = static_uv[variant - 100];
			vec2 sz = r.zw * atlas_px;
			pos = vec2((corner.x - 0.5) * sz.x, (corner.y - 1.0) * sz.y);
			if (sway) {
				float h = 1.0 - corner.y;
				pos.x += sin(TIME * 1.4 + MODEL_MATRIX[3].x * 0.05) * h * 1.6;
			}
			uvr = r;
		}
	} else {
		// ---- юніт ----
		int kind = int(variant_anim[variant] + 0.5);   // 0 ближній бій, 1 лук
		float t = cd.y;
		float walk_w = TIME * 10.0 + seed * TAU_F;
		float sw = sin(walk_w);
		float cw = cos(walk_w);
		float idle = sin(TIME * 2.0 + seed * TAU_F);

		float lean = 0.0;
		vec2 body = vec2(0.0);
		float leg_b = 0.0;
		float leg_f = 0.0;
		float arm_b = 0.0;
		float arm_f = 0.0;
		float head_a = 0.0;
		float weap = 0.0;
		float eff_alpha = 0.0;
		float eff_a = 0.0;
		float bob = 0.0;
		vec2 weap_off = vec2(0.0);
		float fall = 0.0;

		if (kind == 0) {
			// ===== мечник =====
			arm_f = -0.9 + idle * 0.04;
			weap = 0.15;
			arm_b = 0.2 + idle * 0.05;
			bob = idle * 0.3;
			if (moving) {
				leg_b = sw * 0.85;
				leg_f = -sw * 0.85;
				arm_b = -sw * 0.7;
				arm_f = -0.9 + sw * 0.12;
				weap = 0.15 + sw * 0.08;
				lean = 0.1;
				bob = -abs(cw) * 1.2;
				head_a = sw * 0.05;
			}
			if (attack) {
				float p1 = ease_out(clamp(t / 0.18, 0.0, 1.0));                 // замах
				float p2 = ease_in(clamp((t - 0.18) / 0.10, 0.0, 1.0));         // удар
				float p3 = clamp((t - 0.30) / 0.25, 0.0, 1.0);                  // повернення
				arm_f = mix(mix(mix(-0.9, 2.6, p1), -1.3, p2), -0.9, p3);
				weap = mix(mix(mix(0.15, -0.9, p1), 2.3, p2), 0.15, p3);
				lean = mix(mix(mix(0.0, -0.28, p1), 0.38, p2), 0.0, p3);
				arm_b = mix(mix(mix(0.2, 1.2, p1), -0.7, p2), 0.2, p3);
				body.x = 3.5 * p2 * (1.0 - p3);
				leg_f = -0.5 * p2 * (1.0 - p3);
				leg_b = 0.5 * p2 * (1.0 - p3);
				head_a = mix(mix(0.0, -0.15, p1), 0.2, p2) * (1.0 - p3);
				eff_alpha = p2 * (1.0 - clamp(p3 / 0.55, 0.0, 1.0));
				eff_a = mix(-1.3, 0.9, p2);
			}
		} else {
			// ===== лучник =====
			arm_f = -0.6 + idle * 0.03;
			weap = 0.15;
			arm_b = 0.1 + idle * 0.05;
			bob = idle * 0.3;
			if (moving) {
				leg_b = sw * 0.85;
				leg_f = -sw * 0.85;
				arm_b = -sw * 0.8;
				arm_f = -0.7 + sw * 0.1;
				lean = 0.08;
				bob = -abs(cw) * 1.1;
				head_a = sw * 0.05;
			}
			if (attack) {
				float p1 = ease_out(clamp(t / 0.34, 0.0, 1.0));                 // натяг
				float p2 = clamp((t - 0.36) / 0.08, 0.0, 1.0);                  // постріл
				float p3 = clamp((t - 0.44) / 0.18, 0.0, 1.0);                  // повернення
				arm_f = -1.5 + 0.16 * p2 * (1.0 - p3);
				arm_b = mix(mix(mix(-0.9, 1.75, p1), 2.1, p2), -0.2, p3);
				weap = -0.12 * p1 * (1.0 - p2) + 0.1 * p2 * (1.0 - p3);
				lean = mix(mix(0.0, -0.12, p1), 0.1, p2) * (1.0 - p3);
				head_a = -0.08 * p1 * (1.0 - p3);
				body.x = -1.0 * p1 * (1.0 - p2) + 1.5 * p2 * (1.0 - p3);
				eff_alpha = (t < 0.36) ? 1.0 : 0.0;       // стріла на тятиві до пострілу
			}
		}

		if (dead) {
			// ===== смерть: падіння, розкинуті кінцівки, зброя вилітає з руки =====
			float u = clamp(t, 0.0, 1.0);
			float dir = (fract(seed * 7.0) > 0.5) ? 1.0 : -1.0;
			fall = ease_out(clamp(u * 2.6, 0.0, 1.0)) * 1.5 * dir;
			arm_b = mix(0.4, 2.3, ease_out(clamp(u * 4.0, 0.0, 1.0)));
			arm_f = mix(-0.6, 2.7, ease_out(clamp(u * 4.0, 0.0, 1.0)));
			leg_b = 0.5 * u * 3.0 * dir;
			leg_f = -0.4 * u * 3.0 * dir;
			head_a = -0.5 * dir * clamp(u * 4.0, 0.0, 1.0);
			lean = -0.2 * dir * clamp(u * 4.0, 0.0, 1.0);
			bob = 0.0;
			float uu = clamp(u * 1.8, 0.0, 1.0);
			weap_off = vec2(dir * 16.0 * uu, 26.0 * uu * uu - 11.0 * uu);
			weap = weap + uu * 9.0 * dir;
			eff_alpha = 0.0;
			moving = false;
		}

		// ---- збираємо скелет (одиниці: пікселі спрайта, ноги на (0,0), y вниз) ----
		vec2 hip = vec2(0.0, -6.0 + bob) + body;
		vec2 sh_f = hip + rot(vec2(2.0, -5.0), lean);
		vec2 sh_b = hip + rot(vec2(-2.0, -5.0), lean);
		vec2 neck = hip + rot(vec2(0.0, -6.0), lean);
		vec2 hand_f = sh_f + rot(vec2(0.0, 5.2), arm_f);
		vec2 hand_b = sh_b + rot(vec2(0.0, 5.2), arm_b);

		vec4 r = part_uv[variant * 8 + part];
		vec2 sz = r.zw * atlas_px;
		vec2 c = corner * sz;
		uvr = r;

		if (part == 0) {            // рука-зад
			pos = sh_b + rot(c - vec2(sz.x * 0.5, 1.0), arm_b);
		} else if (part == 1) {     // нога-зад
			pos = hip + vec2(-1.5, 0.0) + rot(c - vec2(sz.x * 0.5, 0.0), leg_b);
		} else if (part == 2) {     // нога-перед
			pos = hip + vec2(1.5, 0.0) + rot(c - vec2(sz.x * 0.5, 0.0), leg_f);
		} else if (part == 3) {     // торс
			pos = hip + rot(c - vec2(sz.x * 0.5, sz.y), lean);
		} else if (part == 4) {     // голова
			pos = neck + rot(c - vec2(sz.x * 0.5, sz.y - 0.5), lean * 0.5 + head_a);
		} else if (part == 5) {     // рука-перед
			pos = sh_f + rot(c - vec2(sz.x * 0.5, 1.0), arm_f);
		} else if (part == 6) {     // зброя в передній руці
			vec2 pivot = (kind == 0) ? vec2(sz.x * 0.5, sz.y - 1.5) : vec2(sz.x - 1.0, sz.y * 0.5);
			pos = hand_f + weap_off + rot(c - pivot, weap);
		} else {                    // ефект
			if (kind == 0) {
				pos = hip + vec2(1.0, -4.0) + rot(c - vec2(0.0, sz.y * 0.5), eff_a);
			} else {
				// наклáдена стріла: від задньої руки до лука
				vec2 d = hand_f - hand_b;
				float ang = atan(d.y, d.x);
				pos = hand_f + rot(c - vec2(sz.x, sz.y * 0.5), ang);
			}
		}
		if (part == 7) {
			alpha *= eff_alpha;
			if (eff_alpha <= 0.001) {
				pos = vec2(0.0);       // приховуємо вироджений чотирикутник
			}
		}
		// падіння навколо ніг
		pos = rot(pos, fall);
	}

	if (flip) {
		pos.x = -pos.x;
	}
	VERTEX = pos + off / scale;
	UV = uvr.xy + corner * uvr.zw;
	v_fa = vec2(flash ? 1.0 : 0.0, alpha);
	COLOR = vec4(1.0);
}

void fragment() {
	vec4 c = texture(TEXTURE, UV);
	COLOR = vec4(mix(c.rgb, vec3(1.0), v_fa.x * 0.7), c.a * v_fa.y);
}
