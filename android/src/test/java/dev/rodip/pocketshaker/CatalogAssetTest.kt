package dev.rodip.pocketshaker

import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/** The contract covers the shipped database, including uncommon ingredients and units. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogAssetTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val catalog by lazy {
        runBlocking { loadCatalog() }
    }

    @Test fun completeIndex() {
        val recipes = catalog.cocktails
        val products = catalog.products
        assertEquals(1163, recipes.size)
        assertEquals(666, products.size)
        assertEquals(242, catalog.bottles.size)
        assertEquals(93, catalog.authors.size)
        assertEquals(266, catalog.byAuthor.values.sumOf { it.size })
        assertEquals("Гамбург", catalog.byId.getValue(13).author?.city)
        assertEquals(13, catalog.search(query = "Йорг Мейер").single().id)
        assertEquals(7675, recipes.sumOf { it.parts.size })
        assertEquals(recipes.size, catalog.byId.size)
        assertEquals(products.size, catalog.ingredients.size)
        assertTrue(products.all { it.name.isNotBlank() && it.icon.startsWith("/uploads/") && it.uses > 0 })
        assertTrue(recipes.all { r ->
            r.slug.startsWith("${r.id}-") && r.name.isNotBlank() && r.photo.startsWith("/uploads/") &&
                r.tags.isNotEmpty() && r.rating in 0.0..5.0 && r.published.isNotEmpty() && r.parts.isNotEmpty() &&
                r.parts.all { p -> p.thousandths > 0 && p.unit in setOf("г", "мл", "шт", "л", "кг") }
        })
        val usage = recipes.flatMap { it.parts }.groupingBy { it.ingredient.id }.eachCount()
        products.forEach { assertEquals(it.name, it.uses, usage[it.id]) }
        assertEquals("1,5\u00A0мл", catalog.byId.getValue(1459).parts.single {
            it.ingredient.name == "Домашнее овощное масло"
        }.label(3))
    }

    @Test fun exhaustiveBarRules() {
        val all = catalog.bottles.map { it.id }.toSet()
        val recipes = catalog.cocktails
        assertEquals(61, recipes.count { it.alcohol.isEmpty() })
        assertEquals(44, recipes.count { it.available(setOf(799)) })
        assertEquals(55, recipes.count { it.available(setOf(799, 36, 47)) })
        for (r in recipes) {
            val expected = r.productIds.intersect(all)
            assertFalse(r.available(emptySet()))
            assertNull(r.missingOne(emptySet()))
            assertEquals(r.name, expected.isEmpty(), "безалкогольные" in r.tags)
            assertEquals(r.name, expected.isNotEmpty(), r.available(all))
            assertEquals(r.name, expected.isNotEmpty(), r.available(expected))
            for (removed in expected) {
                val partial = expected - removed
                assertFalse(r.name, r.available(partial))
                assertEquals(r.name, removed.takeIf { partial.isNotEmpty() }, r.missingOne(partial)?.id)
            }
        }
        // Every possible single bottle, including aromatic bitters and low-proof drinks.
        val expectedSingles = recipes.filter { it.alcohol.size == 1 }.groupBy { it.alcohol.single().id }
        for (id in all) {
            val bar = setOf(id)
            assertEquals(expectedSingles[id].orEmpty(), recipes.filter { it.available(bar) })
            assertTrue(recipes.filter { it.missingOne(bar) != null }.all { id in it.productIds && it.alcohol.size == 2 })
        }
    }

    @Test fun wellKnownRecipesAndAliases() {
        fun recipe(id: Int) = catalog.byId.getValue(id)
        fun spirits(id: Int) = recipe(id).alcohol.map { it.id }.toSet()
        assertEquals(setOf(799, 36, 47), spirits(55))
        assertEquals(setOf(799), spirits(368))
        assertEquals(setOf(88), spirits(57))
        assertEquals(setOf(122, 258), spirits(1098))
        assertEquals(setOf(394, 55, 54), spirits(164))
        assertEquals(setOf(63), spirits(864))
        assertTrue(recipe(57).available(setOf(88, 799)))
        assertFalse(recipe(57).available(setOf(86)))
        for (term in listOf("Б52", "B52", "б-52", "B 52")) {
            assertEquals(164, catalog.search(query = term).first().id)
        }
        for ((term, id) in mapOf("джин сухой" to 799, "красный вермут" to 36,
            "кампари" to 47, "cointreau" to 54, "Бейлис" to 394, "Ликёр кофейный" to 55)) {
            assertEquals(term, id, catalog.bottles.matching(term).first().id)
        }
        assertTrue(catalog.search(query = "Negroni", filters = Filters(include = setOf(799), exclude = setOf(47)))
            .any { it.name == "Белый негрони" })
    }

    @Test fun filtersIncludeLabelsBeyondRecipePreview() {
        assertEquals(7, catalog.tagOptions.size)
        assertEquals(115, catalog.tagOptions.values.sumOf { it.size })
        val classics = catalog.search(filters = Filters(tags = setOf("классика")))
        assertEquals(59, classics.size)
        assertTrue(classics.map { it.id }.containsAll(listOf(55, 57, 39)))
        assertTrue("простые" in catalog.byId.getValue(368).tags)
        assertTrue("шоты" in catalog.byId.getValue(164).tags)
        assertTrue("смешивают билдом" in catalog.byId.getValue(55).tags)
    }

    @Test fun savedLibraryIgnoresUnknownIds() {
        val storage = LibraryStore(app)
        val library = Library(
            bar = setOf(799, 88, 31, -42), favorites = setOf(55, -1), plan = mapOf(55 to 3, 0 to 4),
            bought = setOf("799-мл")
        )
        try {
            storage.save(library)
            assertEquals(library.copy(bar = setOf(799, 88), favorites = setOf(55), plan = mapOf(55 to 3)),
                LibraryStore(app).load(catalog))
        } finally {
            storage.save(Library())
        }
    }

    @Test fun readsCachedPagesWithoutAConnection() = runBlocking {
        val dir = File(app.cacheDir, "test-steps").apply { mkdirs() }
        val recipe = catalog.byId.getValue(55)
        val product = catalog.ingredients.getValue(799)
        val local = InshakerPages(dir.toOkioPath()) { error("Unexpected request") }
        try {
            dir.resolve("${recipe.slug}.json").writeText("""["Первый шаг","Второй шаг"]""")
            dir.resolve("good-${product.id}.json").writeText("""["Описание"]""")
            dir.resolve("about-${recipe.slug}.json").writeText("""["Пояснение"]""")
            assertEquals(listOf("Первый шаг", "Второй шаг"), local.instructions(recipe).steps)
            assertEquals("Пояснение", local.instructions(recipe).about)
            assertEquals("Описание", local.ingredient(product))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun disconnectedAndEmptyResponsesAreNotCached() = runBlocking {
        val directory = File(app.cacheDir, "test-reconnect")
        val recipe = catalog.byId.getValue(13)
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val html = when (++calls) {
                1 -> throw IOException("offline")
                2 -> "<html><body>No recipe</body></html>"
                3 -> """<ul class="steps"><li>Первый шаг</li><li>Второй шаг</li></ul>
                    <div id="cocktail-tag-text"><blockquote class="body">Описание</blockquote></div>"""
                else -> error("Expected a cached response")
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(html.toResponseBody()).build()
        }.build()
        try {
            val pages = InshakerPages(directory.toOkioPath()) { requestPage(it, client::newCall) }
            repeat(2) {
                val failure = runCatching { pages.instructions(recipe) }.exceptionOrNull()
                assertTrue("Unexpected result: $failure", failure is IOException)
            }
            val expected = Instructions.Ready(listOf("Первый шаг", "Второй шаг"), "Описание")
            assertEquals(expected, pages.instructions(recipe))
            assertEquals(expected, InshakerPages(directory.toOkioPath()) { requestPage(it, client::newCall) }.instructions(recipe))
            assertEquals(3, calls)
        } finally {
            directory.deleteRecursively()
        }
    }
}
