class_name SpriteIds
extends RefCounted
## Спільні числа між атласом, записом буфера і шейдером `unit_batch.gdshader`.

const PARTS := 8              # частин тіла на юніта
const MAX_VARIANTS := 16      # макс. (тип юніта x фракція); розмір масивів у шейдері
const MAX_STATIC := 16        # макс. статичних спрайтів (дерева, будинки)
const STATIC_OFFSET := 100    # variant >= 100 => статичний спрайт (variant-100 = індекс)
const TREE_BASE := 0          # 3 варіанти дерев
const HOUSE_BASE := 3         # будинок кожної фракції


static func unit_variant(type_idx: int, faction: int) -> int:
	return type_idx * Cfg.FACTION_COUNT + faction
