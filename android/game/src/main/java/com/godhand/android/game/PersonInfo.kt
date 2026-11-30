package com.godhand.android.game

/** Ukrainian texts for the person card and the stock window. Ids are the constants in People.kt and GameSim. */
object PersonInfo {
    val TRAIT_NAMES = arrayOf("Працьовитий", "Ледачий", "Хоробрий", "Добрий", "Цікавий", "Скептик")
    val SKILL_NAMES = arrayOf("Рубання дерев", "Видобуток каменю", "Будівництво")

    fun traitList(sim: GameSim, p: Int): String {
        val out = ArrayList<String>()
        for (t in 0 until TRAIT_COUNT) if (sim.people.hasTrait(p, t)) out.add(TRAIT_NAMES[t])
        return if (out.isEmpty()) "немає" else out.joinToString(", ")
    }

    fun activityText(a: Int): String = when (a) {
        A_WANDER -> "гуляє біля табору"
        A_TO_TREE -> "йде до дерева"
        A_CHOP -> "рубає дерево"
        A_TO_BOULDER -> "йде до валуна"
        A_BREAK -> "розбиває валун"
        A_CARRY -> "несе до уламків корабля"
        A_TO_SITE -> "йде на будівництво"
        A_BUILD -> "будує"
        A_NO_NODES -> "поблизу нічого немає"
        A_NO_PATH -> "не знає, як пройти"
        else -> "чекає"
    }

    /** Short "why": a task from the settlement, or free gathering that any task interrupts. */
    fun purposeText(sim: GameSim, p: Int): String {
        val pp = sim.people
        return when (pp.state[p].toInt()) {
            S_BUILD, S_WALK_TO_SITE -> "завдання поселення"
            S_WANDER -> "немає справ"
            S_IDLE -> if (pp.activity[p].toInt() == A_NO_NODES || pp.activity[p].toInt() == A_NO_PATH) "немає справ" else "перепочиває"
            else -> if (pp.freeJob[p]) "запас, коли немає завдань" else "завдання поселення"
        }
    }

    fun stateText(state: Int): String = when (state) {
        S_WALK_TO_NODE, S_WALK_TO_STOCK, S_WALK_TO_SITE, S_WANDER -> "в дорозі"
        S_WORK_NODE, S_BUILD -> "працює"
        S_DEPOSIT -> "складає"
        else -> "відпочиває"
    }

    fun resourceName(kind: Int): String = when (kind) { KIND_WOOD -> "Дерево"; KIND_STONE -> "Камінь"; else -> "?" }
    /** ARGB colour of the placeholder icon of a resource. */
    fun resourceColor(kind: Int): Int = when (kind) { KIND_WOOD -> 0xFFB07C3E.toInt(); KIND_STONE -> 0xFFB4B4BE.toInt(); else -> 0xFF888888.toInt() }
}
