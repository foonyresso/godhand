# view/art/

Процедурний піксель-арт (малюється кодом, бінарних ассетів нема) і пакування в атлас.

- `atlas.gd` збирає всі спрайти в один атлас, віддає UV для шейдера
- `sprite_ids.gd` спільні числа з шейдером (частин на юніта, межі масивів)
- `pixel_util.gd` малювання з рядків, палітра юніта
- `building_art.gd`, `nature_art.gd`, `misc_art.gd` будинки, дерева, тінь/стріла/світло
- `units/art_<id>.gd` частини тіла кожного типу юніта

Новий юніт: створіть `units/art_<id>.gd` зі `static func build(main: Color) -> Array[Image]`
(8 частин у порядку з `art_swordsman.gd`) і додайте в `ContentRegistry.UNIT_ART`.
