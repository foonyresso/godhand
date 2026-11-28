# powers/

«Руки божі». Кожна сила в своїй папці: інструмент (`GameTool`) + власний візуал.

- `meteor/meteor_tool.gd` логіка сили (радіус, шкода через `sim.blast`, тряска камери)
- `meteor/meteor_fx.gd` візуал падіння

Нова сила: папка `powers/<назва>/`, клас-нащадок `GameTool`, рядок у `ContentRegistry.make_tools()`.
Шкода по площі: `ctx.sim.blast(...)`; вибух-візуал: `Explosion.spawn(...)`; тряска/спалах: сигнали `ctx.bus`.
