package dev.rodip.pocketshaker

import kotlin.test.*

class CatalogTest {
    private val gin = Ingredient(799, "Лондонский сухой джин", true)
    private val bitter = Ingredient(47, "Красный биттер", true)
    private val vermouth = Ingredient(36, "Красный вермут", true)
    private val tonic = Ingredient(492, "Тоник", false)
    private val ice = Ingredient(31, "Лёд в кубиках", false)
    private fun dose(item: Ingredient, amount: String = "30", unit: String = "мл") = Measure(item, amount.toThousandths(), unit)
    private val negroni = Recipe(55, "Негрони", listOf(dose(gin), dose(bitter), dose(vermouth), dose(ice,"120","г")),
        listOf("крепкие", "горькие"), en = "Negroni")
    private val ginTonic = Recipe(368, "Джин тоник", listOf(dose(gin,"50"), dose(tonic, "150"), dose(ice, "180", "г")),
        listOf("слабоалкогольные", "горькие"), en = "Gin Tonic")
    private val soda = Recipe(3, "Тоник со льдом", listOf(dose(tonic), dose(ice, "3", "шт")), listOf("безалкогольные"))
    private val catalog = Catalog(listOf(negroni, ginTonic, soda), listOf(gin, bitter, vermouth, tonic, ice),
        mapOf("Крепость" to listOf("крепкие", "слабоалкогольные", "безалкогольные"), "Вкус" to listOf("горькие")))

    @Test fun exactBottleMatching() {
        assertTrue(catalog.cocktails.none { it.available(emptySet()) })
        assertEquals(listOf(ginTonic), catalog.cocktails.filter { it.available(setOf(gin.id)) })
        assertNull(negroni.missingOne(setOf(gin.id)))
        assertSame(bitter, negroni.missingOne(setOf(gin.id, vermouth.id)))
        assertNull(ginTonic.missingOne(setOf(bitter.id)))
        val bar = setOf(gin.id, bitter.id, vermouth.id, 1000)
        assertTrue(negroni.available(bar))
        assertTrue(ginTonic.available(bar))
        assertFalse(soda.available(bar))
        assertNull(soda.missingOne(bar))
        assertEquals(listOf(tonic, ice), ginTonic.extras)
    }

    @Test fun searchAcceptsBothScriptsAndTypos() {
        assertSame(ginTonic, catalog.search(query = "ДЖИН-тоник").first())
        assertSame(negroni, catalog.search(query = "Negroni").first())
        assertSame(negroni, catalog.search(query = "кампари").single())
        assertEquals(3, catalog.search(query = "лед").size)
        assertSame(negroni, catalog.suggestion("Негронио", catalog.cocktails))
        assertNull(catalog.suggestion("фывапролдж", catalog.cocktails))
        assertEquals(listOf(ginTonic), catalog.similar(negroni))
    }

    @Test fun facetsAllowAlternativesButCombineDifferentGroups() {
        val tags = setOf("крепкие", "слабоалкогольные", "горькие")
        assertEquals(2, catalog.search(filters = Filters(tags)).size)
        assertEquals(ginTonic, catalog.search(filters = Filters(tags, include = setOf(gin.id), exclude = setOf(bitter.id))).single())
        assertTrue(catalog.search(filters = Filters(setOf("безалкогольные", "горькие"))).isEmpty())
    }

    @Test fun partyListAddsLikeUnitsOnly() {
        val plan = mapOf(negroni.id to 2, ginTonic.id to 1, soda.id to 1)
        val need = catalog.shoppingList(plan)
        assertEquals("110\u00A0мл", need.single { it.ingredient == gin }.label())
        assertEquals("420\u00A0г", need.single { it.key == "31-г" }.label())
        assertEquals("3\u00A0шт", need.single { it.key == "31-шт" }.label())
        assertEquals("1,5\u00A0мл", dose(bitter, "0.5").label(3))
        assertEquals("1200\u00A0г", dose(ice, "1.2", "кг").baseUnits().label())
        assertEquals("2800\u00A0мл", dose(tonic, "2.8", "л").baseUnits().label())
        val checked = Library(plan = plan, bought = need.map { it.key }.toSet())
        val changed = checked.withServings(catalog, ginTonic.id, 2)
        assertFalse("799-мл" in changed.bought)
        assertTrue("31-шт" in changed.bought)
    }

    @Test fun fixedPointKeepsFractionalAndMixedUnitsExact() {
        assertEquals("0,099\u00A0мл", dose(bitter, "0.001").label(99))
        assertEquals("2,8\u00A0л", dose(tonic, "2.800", "л").label())
        assertFailsWith<IllegalArgumentException> { "0.0001".toThousandths() }
        val jug = Recipe(4, "Кувшин", listOf(dose(tonic, "1.25", "л"), dose(tonic, "0.3")), emptyList())
        val list = Catalog(listOf(jug), listOf(tonic), emptyMap()).shoppingList(mapOf(4 to 3))
        assertEquals("3750,9\u00A0мл", list.single().label())
    }

    @Test fun menuCapsServingsAndRetainsOnlyUnchangedOrReducedPurchases() {
        val plan = mapOf(negroni.id to 2)
        val checked = Library(plan = plan, bought = catalog.shoppingList(plan).map { it.key }.toSet())
        val reduced = checked.withServings(catalog, negroni.id, 1)
        assertEquals(checked.bought, reduced.bought)
        val increased = reduced.withServings(catalog, negroni.id, 100)
        assertEquals(99, increased.plan[negroni.id])
        assertTrue(increased.bought.isEmpty())
        assertEquals(Library(), checked.withServings(catalog, negroni.id, 0))
    }

    @Test fun russianCounts() {
        assertEquals("1 коктейль", 1.drinks())
        assertEquals("12 коктейлей", 12.drinks())
        assertEquals("22 коктейля", 22.drinks())
        assertEquals("111 коктейлей", 111.drinks())
        assertEquals("121 коктейль", 121.drinks())
    }
}
