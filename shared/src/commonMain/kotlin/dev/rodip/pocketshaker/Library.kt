package dev.rodip.pocketshaker

data class Library(
    val bar: Set<Int> = emptySet(),
    val favorites: Set<Int> = emptySet(),
    val plan: Map<Int, Int> = emptyMap(),
    val bought: Set<String> = emptySet(),
) {
    fun withServings(catalog: Catalog, id: Int, count: Int): Library {
        val updated = if (count < 1) plan - id else plan + (id to count.coerceAtMost(99))
        // Recheck items whose required amount increased, keep unrelated checkmarks.
        val before = catalog.shoppingList(plan).associateBy(Measure::key)
        val checked = catalog.shoppingList(updated).filter { need ->
            need.key in bought && before[need.key]?.let { it.thousandths >= need.thousandths } == true
        }.map { it.key }.toSet()
        return copy(plan = updated, bought = checked)
    }
}

/** Preserve selection order and the original Android preference keys. */
interface LibraryStorage {
    fun read(key: String): String?
    fun readBought(): Set<String>
    fun write(values: Map<String, String>, bought: Set<String>)

    fun load(catalog: Catalog): Library {
        fun ids(key: String) = read(key).orEmpty().split(",").mapNotNull { it.toIntOrNull() }
        val plan = read("plan").orEmpty().split(",").mapNotNull { line ->
            val id = line.substringBefore(':').toIntOrNull()
            val n = line.substringAfter(':', "").toIntOrNull()
            if (id != null && id in catalog.byId && n != null && n in 1..99) id to n else null
        }
        return Library(
            bar = ids("bar").filter { catalog.ingredients[it]?.alcohol == true }.toSet(),
            favorites = ids("favorites").filter { it in catalog.byId }.toSet(),
            plan = plan.toMap(),
            bought = readBought()
        )
    }

    fun save(lib: Library) {
        write(mapOf(
            "bar" to lib.bar.joinToString(","),
            "favorites" to lib.favorites.joinToString(","),
            "plan" to lib.plan.entries.joinToString(",") { "${it.key}:${it.value}" }
        ), lib.bought)
    }
}
