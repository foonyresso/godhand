class_name EventBus
extends RefCounted
## Шина подій для ВІЗУАЛУ та UI. Модулі не знають один про одного:
## хтось викликає `bus.shake_requested.emit(...)`, хтось на це підписаний.
## Симуляція сюди не пише: її події (`SimEvents`) перетворює `EventRouter`.

# --- перетворені події симуляції (позиції світові) ---
signal unit_hit(wpos: Vector2)
signal unit_died(wpos: Vector2)
signal unit_spawned(wpos: Vector2, faction: int)
signal house_destroyed(wpos: Vector2)
signal tree_burned(wpos: Vector2)
signal arrow_missed(wpos: Vector2)

# --- запити до презентації ---
signal shake_requested(amount: float)
signal flash_requested(alpha: float)
signal toast_requested(text: String)
