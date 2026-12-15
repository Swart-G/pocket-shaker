package dev.rodip.pocketshaker

import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.IOException
import kotlin.random.Random
import kotlin.test.*

class InshakerPagesTest {
    @Test fun retriesBrokenPagesAndReloadsOnlyExtractedTextOffline() = runTest {
        val fs = FileSystem.SYSTEM
        val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "pocket-shaker-${Random.nextLong()}"
        val gin = Ingredient(799, "Джин", true)
        val recipe = Recipe(55, "Негрони", emptyList(), emptyList(), slug = "55-negroni")
        var requests = 0
        try {
            fs.createDirectories(directory)
            fs.write(directory / "55-negroni.json") { writeUtf8("[broken") }
            val pages = InshakerPages(directory) { url ->
                when (++requests) {
                    1 -> throw IOException("offline")
                    2 -> "<p>Not a recipe</p>"
                    3 -> {
                        assertEquals(recipe.url, url)
                        """<ul class="steps"><li>Добавь <b>лёд</b></li><li>Смешай&nbsp;напитки</li></ul>
                           <div id="cocktail-tag-text"><blockquote class="body">О напитке</blockquote></div>
                           <p>Посторонний текст</p>"""
                    }
                    4 -> {
                        assertEquals("$SOURCE/goods/799", url)
                        """<div class="common-box good"><p id="goods-text">Описание</p></div>"""
                    }
                    else -> error("Unexpected request")
                }
            }
            repeat(2) { assertFailsWith<IOException> { pages.instructions(recipe) } }
            val steps = Instructions.Ready(listOf("Добавь лёд", "Смешай напитки"), "О напитке")
            assertEquals(steps, pages.instructions(recipe))
            assertEquals("Описание", pages.ingredient(gin))
            val offline = InshakerPages(directory) { error("Offline reads must use the cache") }
            assertEquals(steps, offline.instructions(recipe))
            assertEquals("Описание", offline.ingredient(gin))
            assertEquals(4, requests)
            assertEquals(setOf("55-negroni.json", "about-55-negroni.json", "good-799.json"),
                fs.list(directory).map { it.name }.toSet())
        } finally {
            fs.deleteRecursively(directory)
        }
    }
}
