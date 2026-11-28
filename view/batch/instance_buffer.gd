class_name InstanceBuffer
extends RefCounted
## Плаский буфер для MultiMesh (2D): на інстанс 16 float.
##   0..7  трансформ (базис x, базис y, зсув)
##   8..11 COLOR       = (vel_x, vel_y, прапорці, прозорість)
##   12..15 CUSTOM     = залежить від шейдера (UV або варіант/час/зерно)

const STRIDE := 16

var data := PackedFloat32Array()
var capacity := 0


func resize(n: int) -> void:
	capacity = n
	data.resize(n * STRIDE)


## Без повороту: масштаб (sx, sy) і позиція (ox, oy).
func put(k: int, sx: float, sy: float, ox: float, oy: float, vx: float, vy: float, flags: int, alpha: float, c: Vector4) -> void:
	put_rot(k, sx, sy, 1.0, 0.0, ox, oy, vx, vy, flags, alpha, c)


## З поворотом (ca = cos, sa = sin).
func put_rot(k: int, sx: float, sy: float, ca: float, sa: float, ox: float, oy: float, vx: float, vy: float, flags: int, alpha: float, c: Vector4) -> void:
	var o := k * STRIDE
	var d := data
	d[o] = sx * ca
	d[o + 1] = -sy * sa
	d[o + 2] = 0.0
	d[o + 3] = ox
	d[o + 4] = sx * sa
	d[o + 5] = sy * ca
	d[o + 6] = 0.0
	d[o + 7] = oy
	d[o + 8] = vx
	d[o + 9] = vy
	d[o + 10] = float(flags)
	d[o + 11] = alpha
	d[o + 12] = c.x
	d[o + 13] = c.y
	d[o + 14] = c.z
	d[o + 15] = c.w
