package dev.rodip.pocketshaker

import platform.Foundation.NSUserDefaults
import kotlin.test.Test
import kotlin.test.assertEquals

class AppleLibraryStoreTest {
    @Test fun reloadsOnlyCurrentRecordsAndPreservesOrder() {
        val suite = "dev.rodip.pocketshaker.tests.library"
        val defaults = NSUserDefaults(suiteName = suite)
        val gin = Ingredient(799, "Джин", true)
        val ice = Ingredient(31, "Лёд", false)
        val recipes = listOf(55, 368).map {
            Recipe(it, "Коктейль", listOf(Measure(gin, 50_000, "мл")), emptyList())
        }
        val catalog = Catalog(recipes, listOf(gin, ice), emptyMap())
        val original = Library(
            bar = setOf(799, 31, -1), favorites = setOf(368, 55, -1),
            plan = mapOf(55 to 2, 368 to 100), bought = setOf("799-мл")
        )
        try {
            AppleLibraryStore(defaults).save(original)
            val actual = AppleLibraryStore(NSUserDefaults(suiteName = suite)).load(catalog)
            assertEquals(original.copy(
                bar = setOf(799), favorites = setOf(368, 55), plan = mapOf(55 to 2)
            ), actual)
            assertEquals(listOf(368, 55), actual.favorites.toList())
        } finally {
            defaults.removePersistentDomainForName(suite)
        }
    }
}
