package dev.rodip.pocketshaker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Instructions {
    data object Loading : Instructions
    data object Unavailable : Instructions
    data class Ready(val steps: List<String>, val about: String = "") : Instructions
}

class ShakerModel(
    private val scope: CoroutineScope,
    private val store: LibraryStorage,
    private val pages: InshakerPages,
) {
    var catalog by mutableStateOf<Catalog?>(null)
        private set
    var library by mutableStateOf(Library())
        private set
    var loadError by mutableStateOf(false)
        private set
    var instructions by mutableStateOf<Map<Int, Instructions>>(emptyMap())
        private set

    init { load() }

    fun load() {
        loadError = false
        scope.launch {
            try {
                val (data, saved) = withContext(Dispatchers.IO) {
                    val data = loadCatalog()
                    data to store.load(data)
                }
                library = saved
                catalog = data
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Pocket Shaker: catalog unavailable ($e)")
                loadError = true
            }
        }
    }

    private fun update(value: Library) {
        library = value
        store.save(value)
    }

    fun setBar(ids: Set<Int>) = update(library.copy(bar = ids))
    fun toggleFavorite(recipe: Recipe) {
        update(library.copy(favorites = library.favorites.toggle(recipe.id)))
        if (recipe.id in library.favorites) fetchSteps(recipe)
    }
    fun setServings(id: Int, count: Int) = update(library.withServings(requireNotNull(catalog), id, count))
    fun toggleBought(key: String) = update(library.copy(bought = library.bought.toggle(key)))
    fun clearPlan() = update(library.copy(plan = emptyMap(), bought = emptySet()))

    suspend fun description(ingredient: Ingredient): String? = withContext(Dispatchers.IO) {
        try {
            pages.ingredient(ingredient)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Pocket Shaker: Description unavailable (${e::class.simpleName})")
            null
        }
    }

    fun fetchSteps(recipe: Recipe) {
        val current = instructions[recipe.id]
        if (current is Instructions.Loading || current is Instructions.Ready) return
        instructions = instructions + (recipe.id to Instructions.Loading)
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { pages.instructions(recipe) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Pocket Shaker: Instructions unavailable (${e::class.simpleName})")
                Instructions.Unavailable
            }
            instructions = instructions + (recipe.id to result)
        }
    }
}
