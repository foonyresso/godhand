package com.godhand.android.content

/** All validated content files of the new game. Grows with each stage. */
class LoadedConfig(val world: WorldConfig, val warnings: List<String>)

/**
 * Loads each file from the downloaded copy first. If it fails validation, the bundled copy is used
 * and a one-line warning is kept. Nothing is half-applied: a file is taken whole or not at all.
 */
object ConfigLoader {
    fun load(override: (String) -> String?, bundled: (String) -> String): LoadedConfig {
        val warnings = ArrayList<String>()
        fun <T> one(name: String, parse: (String) -> T): T {
            val o = override(name)
            if (o != null) {
                try { return parse(o) } catch (e: Exception) { warnings.add("Контент $name відхилено: ${e.message}") }
            }
            return parse(bundled(name))
        }
        return LoadedConfig(one(WorldConfig.FILE, WorldConfig::parse), warnings)
    }
}
