package dev.rodip.pocketshaker

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import kotlin.random.Random

const val MAX_PAGE_BYTES = 2_000_000L

/** Only extracted text is persisted. Keep the filenames and JSON arrays from Android 1.0. */
class InshakerPages(
    private val directory: Path,
    private val request: suspend (String) -> String
) {
    private val fs = FileSystem.SYSTEM

    suspend fun instructions(recipe: Recipe): Instructions.Ready {
        val key = recipe.slug
        val about = "about-$key"
        saved(key)?.let { return Instructions.Ready(it, saved(about).orEmpty().joinToString("\n\n")) }
        val page = Ksoup.parse(request(recipe.url), recipe.url)
        val steps = page.lines("ul.steps > li")
        if (steps.isEmpty()) throw IOException("No steps for $key")
        val description = page.lines("#cocktail-tag-text blockquote.body")
        if (description.isNotEmpty()) save(about, description)
        save(key, steps)
        return Instructions.Ready(steps, description.joinToString("\n\n"))
    }

    suspend fun ingredient(item: Ingredient): String {
        val key = "good-${item.id}"
        val url = "$SOURCE/goods/${item.id}"
        val lines = saved(key) ?: Ksoup.parse(request(url), url).lines(".common-box.good #goods-text")
            .also {
                if (it.isEmpty()) throw IOException("No ingredient for $key")
                save(key, it)
            }
        return lines.joinToString("\n\n")
    }

    private fun Document.lines(selector: String) = select(selector)
        .map { it.text().replace('\u00a0', ' ').trim() }.filter(String::isNotEmpty)

    private fun saved(key: String): List<String>? = try {
        val path = directory / "$key.json"
        if (!fs.exists(path)) null else fs.read(path) {
            Json.decodeFromString<List<String>>(readUtf8()).takeIf { it.isNotEmpty() && it.all(String::isNotBlank) }
        }
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    private fun save(key: String, lines: List<String>) {
        try {
            fs.createDirectories(directory)
            val temp = directory / "$key-${Random.nextLong()}.tmp"
            try {
                fs.write(temp, mustCreate = true) { writeUtf8(Json.encodeToString(lines)) }
                fs.atomicMove(temp, directory / "$key.json")
            } finally {
                fs.delete(temp, mustExist = false)
            }
        } catch (_: IOException) {
            // A full cache must not prevent reading a successful response.
        }
    }
}
