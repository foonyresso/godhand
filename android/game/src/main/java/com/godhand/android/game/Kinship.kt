package com.godhand.android.game

/**
 * Kinship names (Stage 4): what every other person is to person [p], from the parents in the Book of births
 * (fatherId, motherId). Mother, father, son, daughter, brother, sister, grandparents, grandchildren, uncle, aunt, nephew, niece,
 * cousins and so on; husband or wife is whoever shares a child with the person (or is the father of an unborn one).
 * Pure functions over [People]; cheap for hundreds of people, so the UI caches the result per person.
 */
object Kinship {
    const val SPOUSE_ORDER = 0

    /** Generations up from [p] to each ancestor (p itself is 0). The nearest path wins. */
    private fun ancestors(pp: People, p: Int): HashMap<Int, Int> {
        val m = HashMap<Int, Int>()
        var level = listOf(p)
        var d = 0
        while (level.isNotEmpty() && d <= 4) {
            val next = ArrayList<Int>()
            for (a in level) {
                if (m.containsKey(a)) continue
                m[a] = d
                if (pp.fatherId[a] >= 0) next.add(pp.fatherId[a])
                if (pp.motherId[a] >= 0) next.add(pp.motherId[a])
            }
            level = next; d++
        }
        return m
    }

    /** Wife or husband: shares a child with [p] (born, or unborn: the due father). -1 if none. Several partners: the first by index. */
    fun spouses(pp: People, count: Int, p: Int): List<Int> {
        val out = ArrayList<Int>()
        for (c in 0 until count) {
            val f = pp.fatherId[c]; val m = pp.motherId[c]
            if (f == p && m >= 0 && m !in out) out.add(m)
            if (m == p && f >= 0 && f !in out) out.add(f)
        }
        if (pp.dueAt[p] > 0.0 && pp.dueFather[p] >= 0 && pp.dueFather[p] !in out) out.add(pp.dueFather[p])
        for (w in 0 until count) if (pp.dueAt[w] > 0.0 && pp.dueFather[w] == p && w !in out) out.add(w)
        return out.sorted()
    }

    /** The name of [q] seen from [p] with its sort order (closer kin first), or null when they are not related. */
    fun relation(pp: People, ap: Map<Int, Int>, q: Int, aq: Map<Int, Int>): Pair<Int, String>? {
        var bestDp = -1; var bestDq = -1
        for ((a, dp) in ap) {
            val dq = aq[a] ?: continue
            if (bestDp < 0 || dp + dq < bestDp + bestDq || (dp + dq == bestDp + bestDq && dp < bestDp)) { bestDp = dp; bestDq = dq }
        }
        if (bestDp < 0) return null
        val man = pp.sex[q].toInt() == 0
        fun g(m: String, f: String) = if (man) m else f
        val name = when {
            bestDq == 0 -> when (bestDp) { 1 -> g("Батько", "Мати"); 2 -> g("Дід", "Баба"); 3 -> g("Прадід", "Прабаба"); else -> g("Предок", "Предок") }
            bestDp == 0 -> when (bestDq) { 1 -> g("Син", "Дочка"); 2 -> g("Онук", "Онука"); 3 -> g("Правнук", "Правнучка"); else -> g("Нащадок", "Нащадок") }
            else -> when (bestDp to bestDq) {
                1 to 1 -> g("Брат", "Сестра")
                1 to 2 -> g("Племінник", "Племінниця")
                1 to 3 -> g("Внучатий племінник", "Внучата племінниця")
                2 to 1 -> g("Дядько", "Тітка")
                3 to 1 -> g("Двоюрідний дід", "Двоюрідна баба")
                2 to 2 -> g("Двоюрідний брат", "Двоюрідна сестра")
                2 to 3 -> g("Двоюрідний племінник", "Двоюрідна племінниця")
                3 to 2 -> g("Двоюрідний дядько", "Двоюрідна тітка")
                3 to 3 -> g("Троюрідний брат", "Троюрідна сестра")
                else -> "Далека рідня"
            }
        }
        return (bestDp + bestDq) to name
    }

    class TreeNode(val person: Int, val label: String)
    /** One generation row of the tree: [generation] is 0 for the person, negative above (parents -1), positive below. */
    class TreeRow(val generation: Int, val nodes: List<TreeNode>)

    /**
     * The family tree of [p] (GAME_DESIGN 4.4): direct ancestors up to 4 generations, the person with brothers, sisters and
     * husband or wife in the middle row, direct descendants down to 4 generations. Every node carries its kin name. Dead people are included.
     */
    fun tree(pp: People, count: Int, p: Int, @Suppress("UNUSED_PARAMETER") nameOf: (Int) -> String): List<TreeRow> {
        val ap = ancestors(pp, p)
        val byGen = java.util.TreeMap<Int, ArrayList<TreeNode>>()
        fun add(g: Int, q: Int, label: String) { byGen.getOrPut(g) { ArrayList() }.add(TreeNode(q, label)) }
        add(0, p, "Ця людина")
        val spouseSet = spouses(pp, count, p)
        for (s in spouseSet) add(0, s, if (pp.sex[s].toInt() == 0) "Чоловік" else "Дружина")
        for (q in 0 until count) {
            if (q == p) continue
            val aq = ancestors(pp, q)
            val r = relation(pp, ap, q, aq) ?: continue
            val up = ap[q]; val down = aq[p]
            when {
                up != null && up in 1..4 -> add(-up, q, r.second)
                down != null && down in 1..4 -> add(down, q, r.second)
                r.second == "Брат" || r.second == "Сестра" -> add(0, q, r.second)
            }
        }
        return byGen.map { (g, n) -> TreeRow(g, n) }
    }

    /** Lines "Мати: Оксана", "Брати: Тарас, Данило" for the card: partner first, then closer kin first. [p] must be below [count]. */
    fun lines(pp: People, count: Int, p: Int, nameOf: (Int) -> String): List<String> {
        val ap = ancestors(pp, p)
        val rows = ArrayList<Triple<Int, String, Int>>() // order, label, person
        for (s in spouses(pp, count, p)) rows.add(Triple(SPOUSE_ORDER, if (pp.sex[s].toInt() == 0) "Чоловік" else "Дружина", s))
        for (q in 0 until count) {
            if (q == p) continue
            val r = relation(pp, ap, q, ancestors(pp, q)) ?: continue
            var label = r.second
            if (label == "Брат" || label == "Сестра") { // half-siblings share one parent only
                val sameF = pp.fatherId[p] >= 0 && pp.fatherId[p] == pp.fatherId[q]
                val sameM = pp.motherId[p] >= 0 && pp.motherId[p] == pp.motherId[q]
                if (sameF && !sameM) label += " по батьку" else if (sameM && !sameF) label += " по матері"
            }
            rows.add(Triple(r.first, label, q))
        }
        rows.sortWith(compareBy({ it.first }, { it.second }, { it.third }))
        val out = ArrayList<String>()
        var i = 0
        while (i < rows.size) {
            var j = i
            while (j < rows.size && rows[j].second == rows[i].second) j++
            out.add(rows[i].second + ": " + (i until j).joinToString(", ") { nameOf(rows[it].third) + if (pp.state[rows[it].third].toInt() == S_DEAD) " †" else "" })
            i = j
        }
        return out
    }
}
