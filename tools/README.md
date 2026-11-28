# tools/

Інструменти гравця. Кожен інструмент = клас-нащадок `GameTool` в окремому файлі.

- `game_tool.gd` базовий клас (id, підпис, гаряча клавіша, `use()`, `draw_cursor()`)
- `build_house_tool.gd` поставити дім фракції
- `spawn_crowd_tool.gd`, `clear_all_tool.gd` налагоджувальні (instant)

"Руки божі" лежать у `powers/` (теж `GameTool`). Реєструються в `content/content_registry.gd`.
