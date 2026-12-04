class_name RecordStore
extends RefCounted
## Зберігає рекорд виживання на пристрої (user://records.cfg).

const PATH := "user://records.cfg"


static func load_into(c: ColonySystem) -> void:
	var cf := ConfigFile.new()
	if cf.load(PATH) != OK:
		return
	c.best_days = int(cf.get_value("survival", "best_days", 0))
	c.best_wealth = float(cf.get_value("survival", "best_wealth", 0.0))


static func save_from(c: ColonySystem) -> void:
	var cf := ConfigFile.new()
	cf.set_value("survival", "best_days", c.best_days)
	cf.set_value("survival", "best_wealth", c.best_wealth)
	cf.save(PATH)
