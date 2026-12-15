package dev.rodip.pocketshaker

import kotlin.math.roundToInt
import kotlin.math.sqrt

const val SOURCE = "https://ru.inshaker.com"
/** Fold case and collapse punctuation in a single pass, also used to index the catalogue. */
fun String.key() = buildString(length) {
    var gap = false
    for (c in this@key) {
        val letter = when (c) {
            'ё', 'Ё' -> 'е'
            in 'A'..'Z', in 'А'..'Я' -> c.lowercaseChar()
            in 'a'..'z', in 'а'..'я', in '0'..'9' -> c
            else -> {
                gap = isNotEmpty()
                continue
            }
        }
        if (gap) append(' ')
        append(letter)
        gap = false
    }
}
fun String.caption() = replaceFirstChar { it.uppercase() }

/** Search aliases never substitute one bottle for another in a recipe. */
private val aliases = mapOf(
    1 to "vodka", 799 to "gin london dry бомбей танкерей бифитер barrister барристер",
    88 to "rum светлый ром bacardi бакарди white", 89 to "gold rum", 101 to "aged rum",
    86 to "dark rum", 54 to "куантро cointreau triple sec",
    47 to "кампари campari martini bitter", 63 to "angostura", 55 to "калуа kahlua",
    93 to "бланко tequila blanco silver", 381 to "желтая tequila gold",
    62 to "bourbon виски whiskey whisky", 40 to "cognac",
    36 to "мартини россо martini rosso", 35 to "мартини экстра драй martini extra dry",
    258 to "игристое вино prosecco", 113 to "absinthe", 122 to "aperol аперол",
    394 to "бейлис бэйлис бейлиз baileys irish cream сливочный ликер",
    318 to "мартини бьянко бианко martini bianco", 430 to "мартини розато martini rosato",
    312 to "егерь ягермейстер jagermeister", 398 to "голубой кюрасао blue curacao",
    666 to "sambuca", 395 to "амаретто amaretto", 402 to "limoncello",
    389 to "spiced rum", 356 to "пиво stout", 1035 to "джек дэниэлс дениелс whiskey whisky",
    662 to "irish whiskey whisky", 287 to "scotch whisky скотч", 125 to "scotch whisky скотч",
    37 to "whisky whiskey", 272 to "rye whiskey", 250 to "japanese whisky",
    114 to "пейшо peychaud", 143 to "mezcal", 667 to "sloe gin", 407 to "малибу malibu"
)

class Ingredient(
    val id: Int,
    val name: String,
    val alcohol: Boolean,
    val icon: String = "",
    val brand: String = "",
    val uses: Int = 0,
    val tags: List<String> = emptyList(),
) {
    val index = listOf(name, brand, aliases[id].orEmpty()).joinToString(" ").key()
    val isIce = name.key() in setOf("лед в кубиках", "дробленый лед", "ледяной куб", "ледяная сфера", "ледяная глыба")
}

/** Match terms in any order, including a common brand or another spelling. */
fun List<Ingredient>.matching(query: String): List<Ingredient> {
    val key = query.key()
    if (key.isEmpty()) return this
    val words = key.split(' ')
    return filter { item -> words.all { it in item.index } }
        .sortedBy { item ->
            when {
                item.index.startsWith(key) -> 0
                words.all { " $it " in " ${item.index} " } -> 1
                else -> 2
            }
        }
}

/** Fixed-point thousandths prevent rounding errors when scaling and summing the menu. */
fun String.toThousandths(): Long {
    val whole = substringBefore('.')
    val fraction = substringAfter('.', "")
    require(whole.length in 1..6 && fraction.length <= 3 && all { it in '0'..'9' || it == '.' })
    return whole.toLong() * 1000 + fraction.padEnd(3, '0').toLong()
}

data class Measure(val ingredient: Ingredient, val thousandths: Long, val unit: String) {
    fun label(servings: Int = 1): String {
        val total = thousandths * servings
        val fraction = (total % 1000).toString().padStart(3, '0').trimEnd('0')
        val number = (total / 1000).toString() + if (fraction.isEmpty()) "" else ",$fraction"
        return "$number\u00A0$unit"
    }
    val key get() = "${ingredient.id}-$unit"
    fun baseUnits(): Measure = when (unit) {
        "л" -> copy(thousandths = thousandths * 1000, unit = "мл")
        "кг" -> copy(thousandths = thousandths * 1000, unit = "г")
        else -> this
    }
}

data class Bartender(val name: String, val city: String, val slug: String) {
    val index = "$name $city".key()
    val url get() = "$SOURCE/barmen/$slug"
}

class Recipe(
    val id: Int,
    val name: String,
    val parts: List<Measure>,
    val tags: List<String>,
    val en: String = "",
    val slug: String = "",
    val photo: String = "",
    val tools: List<String> = emptyList(),
    val rating: Double = 0.0,
    val votes: Int = 0,
    val likes: Int = 0,
    val published: String = "",
    val author: Bartender? = null,
) {
    val url get() = "$SOURCE/cocktails/$slug"
    val alcohol = parts.mapNotNull { it.ingredient.takeIf(Ingredient::alcohol) }.distinctBy { it.id }
    val productIds = parts.map { it.ingredient.id }.toSet()
    val extras = parts.map { it.ingredient }.filterNot { it.alcohol }
    val complexity = parts.count { !it.ingredient.isIce }
    val titleKey = name.key()
    val englishKey = en.key()
    val compactTitle = titleKey.replace(" ", "")
    val compactEnglish = englishKey.replace(" ", "")
    val index = "$titleKey $englishKey $compactTitle $compactEnglish " +
        parts.joinToString(" ") { it.ingredient.index } + " " + tags.joinToString(" ").key() +
        " " + author?.index.orEmpty()
    val ratingLabel get() = (rating * 10).roundToInt().let { "${it / 10},${it % 10}" }

    fun available(bar: Set<Int>): Boolean = alcohol.isNotEmpty() && alcohol.all { it.id in bar }

    /** At least one chosen bottle must be used. Mocktails belong in the catalogue. */
    fun missingOne(bar: Set<Int>): Ingredient? {
        if (alcohol.size < 2) return null
        return alcohol.filterNot { it.id in bar }.singleOrNull()
    }
}

enum class Order(val label: String) {
    Popular("По популярности"), Rating("По рейтингу"), Easy("Сначала простые"),
    Hard("Сначала сложные"), Name("По алфавиту"), New("Сначала новые")
}

data class Filters(
    val tags: Set<String> = emptySet(),
    val include: Set<Int> = emptySet(),
    val exclude: Set<Int> = emptySet(),
    val order: Order = Order.Popular,
) {
    val size get() = tags.size + include.size + exclude.size
    fun withIngredient(id: Int) = when (id) {
        in include -> copy(include = include - id, exclude = exclude + id)
        in exclude -> copy(exclude = exclude - id)
        else -> copy(include = include + id)
    }
}

fun <T> Set<T>.toggle(value: T) = if (value in this) this - value else this + value

class Catalog(
    val cocktails: List<Recipe>,
    val products: List<Ingredient>,
    val groups: Map<String, List<String>>,
) {
    val byId = cocktails.associateBy { it.id }
    val ingredients = products.associateBy { it.id }
    val bottles = products.filter(Ingredient::alcohol)
    val authors = cocktails.mapNotNull { it.author }.associateBy { it.slug }
    val byAuthor = cocktails.filter { it.author != null }.groupBy { requireNotNull(it.author).slug }
    private val knownTags = cocktails.flatMapTo(hashSetOf()) { it.tags }
    val tagOptions = groups.mapValues { (_, options) -> options.filter { it in knownTags } }
        .filterValues { it.isNotEmpty() }

    // OR within a facet, AND across facets. A selected ingredient is always required.
    fun search(
        source: List<Recipe> = cocktails, query: String = "", filters: Filters = Filters(),
    ): List<Recipe> {
        val q = query.key()
        if (q.isEmpty() && filters.size == 0 && filters.order == Order.Popular) return source
        val words = q.split(' ').filter(String::isNotBlank)
        val facets = groups.values.map { it.intersect(filters.tags) }.filter { it.isNotEmpty() }
        val candidates = source.filter { recipe ->
            recipe.productIds.containsAll(filters.include) &&
                filters.exclude.none { it in recipe.productIds } &&
                facets.all { choices -> choices.any { it in recipe.tags } } &&
                words.all { it in recipe.index }
        }
        // The import is already sorted by the number of Inshaker recommendations.
        return when (filters.order) {
            Order.Popular -> if (q.isEmpty()) candidates else candidates.sortedBy {
                when {
                    it.titleKey == q || it.englishKey == q || it.compactTitle == q || it.compactEnglish == q -> 0
                    it.titleKey.startsWith(q) || it.englishKey.startsWith(q) -> 1
                    q in it.titleKey || q in it.englishKey -> 2
                    else -> 3
                }
            }
            Order.Rating -> candidates.sortedWith(compareByDescending<Recipe> { it.rating }.thenByDescending { it.votes })
            Order.Easy -> candidates.sortedBy { it.complexity }
            Order.Hard -> candidates.sortedByDescending { it.complexity }
            Order.Name -> candidates.sortedBy { it.titleKey }
            Order.New -> candidates.sortedWith(compareByDescending<Recipe> { it.published }.thenByDescending { it.id })
        }
    }

    /** Offer a near match, never silently change a user's query. */
    fun suggestion(query: String, candidates: List<Recipe>): Recipe? {
        val key = query.key()
        if (key.length !in 4..60) return null
        val budget = if (key.length < 6) 1 else 2
        var distance = budget + 1
        var match: Recipe? = null
        for (recipe in candidates) {
            for (name in listOf(recipe.titleKey, recipe.englishKey)) {
                if (kotlin.math.abs(key.length - name.length) >= distance) continue
                val score = editDistance(key, name)
                if (score < distance) {
                    match = recipe
                    distance = score
                }
            }
        }
        return match
    }

    /** DrinkGenius-style cosine similarity over ingredient IDs, with low weight for ice. */
    fun similar(recipe: Recipe, limit: Int = 4): List<Recipe> {
        fun weight(i: Int) = when {
            ingredients.getValue(i).isIce -> .03
            ingredients.getValue(i).alcohol -> 2.0
            else -> 1.0
        }
        val norm = recipe.productIds.sumOf(::weight)
        return cocktails.asSequence().filter { it.id != recipe.id }
            .mapNotNull { other ->
                var common = 0.0
                var size = 0.0
                for (id in other.productIds) {
                    val w = weight(id)
                    size += w
                    if (id in recipe.productIds) common += w
                }
                if (common < 1.0) null else other to common / sqrt(norm * size)
            }.sortedByDescending { it.second }.take(limit).map { it.first }.toList()
    }
}

private fun editDistance(a: String, b: String): Int {
    val row = IntArray(b.length + 1) { it }
    for (i in a.indices) {
        var diagonal = row[0]
        row[0] = i + 1
        for (j in b.indices) {
            val above = row[j + 1]
            row[j + 1] = minOf(row[j] + 1, above + 1, diagonal + if (a[i] == b[j]) 0 else 1)
            diagonal = above
        }
    }
    return row.last()
}

/** Quantities in a different unit (e.g. pieces and grams) are separate purchases. */
fun Catalog.shoppingList(plan: Map<Int, Int>): List<Measure> = plan.entries
    .flatMap { (id, count) ->
        byId[id]?.parts.orEmpty().map { it.copy(thousandths = it.thousandths * count).baseUnits() }
    }.groupBy(Measure::key).values
    .map { items -> items.first().copy(thousandths = items.sumOf { it.thousandths }) }
    .sortedWith(compareByDescending<Measure> { it.ingredient.alcohol }.thenBy { it.ingredient.name })

fun Int.forms(one: String, few: String, many: String): String = when {
    this % 100 in 11..14 -> many
    this % 10 == 1 -> one
    this % 10 in 2..4 -> few
    else -> many
}

fun Int.drinks() = "$this " + forms("коктейль", "коктейля", "коктейлей")
fun Int.portions() = "$this " + forms("порция", "порции", "порций")
fun Int.bottles() = "$this " + forms("бутылка", "бутылки", "бутылок")
