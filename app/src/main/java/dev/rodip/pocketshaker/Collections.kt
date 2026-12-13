package dev.rodip.pocketshaker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun IngredientsDirectory() {
    val session = LocalSession.current
    val products = session.data.products
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf("Все") }
    var ordered by rememberSaveable { mutableStateOf(false) }
    val matching = remember(query, mode, ordered) {
        products.matching(query).filter {
            when (mode) {
                "Алкоголь" -> it.alcohol
                "Без алкоголя" -> !it.alcohol
                else -> true
            }
        }.let { if (ordered) it.sortedBy { product -> product.name.key() } else it }
    }
    BackHandler(query.isNotEmpty()) { query = "" }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Справочник", session.back) {
            if (session.data.authors.isNotEmpty()) TextButton(onClick = session::bartenders) {
                Text("Бармены")
                Glyph(Symbol.Right, Modifier.padding(start = 4.dp), size = 14.dp)
            }
        }
        SearchField(query, "Найти ингредиент", Modifier.fillMaxWidth().padding(horizontal = Edge)) { query = it }
        LazyRow(
            Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(horizontal = Edge)
        ) {
            items(listOf("Все", "Алкоголь", "Без алкоголя")) { label -> Choice(label, label == mode) { mode = label } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Edge), verticalAlignment = Alignment.CenterVertically) {
            val n = matching.size
            Text("$n " + n.forms("ингредиент","ингредиента","ингредиентов"), style = bold(15), modifier = Modifier.weight(1f))
            TextButton(onClick = { ordered = !ordered }) {
                Text(if (ordered) "По алфавиту" else "По популярности", style = bold(13))
                Glyph(Symbol.Sort, Modifier.padding(start = 6.dp), size = 16.dp)
            }
        }
        key(mode, ordered, query) {
            LazyColumn(Modifier.weight(1f)) {
                if (matching.isEmpty()) item {
                    EmptyMessage(Symbol.Search, "Нет совпадений", "Попробуйте другое название.", "Сбросить поиск") {
                        query = ""; mode = "Все"
                    }
                }
                items(matching, key = { it.id }) { ingredient ->
                    ProductRow(ingredient, onClick = { session.ingredient(ingredient.id) }) {
                        if (ingredient.id in session.model.library.bar) Glyph(Symbol.Check, color = Pine)
                        Glyph(Symbol.Right, color = Muted, size = 18.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun IngredientScreen(item: Ingredient) {
    val session = LocalSession.current
    val model = session.model
    val inBar = item.id in model.library.bar
    val ctx = LocalContext.current
    val description by produceState<String?>(null, item.id) { value = model.description(item) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var order by rememberSaveable { mutableStateOf(Order.Popular) }
    val recipes = remember(item, order) { session.data.search(filters = Filters(include = setOf(item.id), order = order)) }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Ингредиент", session.back) {
            Action(Symbol.Share, "Открыть на Inshaker") { openSource(ctx, "$SOURCE/goods/${item.id}") }
        }
        LazyVerticalGrid(
            columns(), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            wide("title") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ProductImage(item, 86.dp)
                    Column {
                        Text(item.name, style = heading(20))
                        Spacer(Modifier.height(6.dp))
                        Text(item.tags.joinToString(", ").caption().ifBlank { if (item.alcohol) "Алкоголь" else "Без алкоголя" },
                            style = body(14), color = Muted)
                    }
                }
            }
            if (item.alcohol) wide("bar") {
                PrimaryButton(
                    if (inBar) "Убрать из бара" else "Добавить в бар", Modifier.fillMaxWidth(),
                    if (inBar) Symbol.Minus else Symbol.Plus, color = if (inBar) Pine else Ink
                ) { model.setBar(model.library.bar.toggle(item.id)) }
            }
            if (description != null) wide("about") {
                Column {
                    val content = description.orEmpty()
                    Text(content, style = body(15), color = Ink, maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (content.length > 130) TextButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "Свернуть" else "Подробнее")
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { openSource(ctx, "$SOURCE/goods/${item.id}") }) {
                            Text("Inshaker", style = body(13), color = Muted)
                            Glyph(Symbol.Share, Modifier.padding(start = 4.dp), size = 14.dp, color = Muted)
                        }
                    }
                }
            }
            wide("count") { ResultHeading(recipes.size, order) { order = it } }
            recipes(recipes)
        }
    }
}

@Composable
fun FavoritesScreen() {
    val session = LocalSession.current
    val lib = session.model.library
    var query by rememberSaveable { mutableStateOf("") }
    var byBar by rememberSaveable { mutableStateOf(false) }
    val matches = remember(lib.favorites, lib.bar, query, byBar) {
        val recipes = lib.favorites.toList().asReversed().mapNotNull { session.data.byId[it] }
        session.data.search(recipes.filter { !byBar || lib.bar.isEmpty() || it.available(lib.bar) }, query)
    }
    BackHandler(query.isNotEmpty()) { query = "" }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Избранное") {
            if (matches.isNotEmpty()) {
                Action(Symbol.Dice, "Случайный из избранного", color = Violet) { session.recipe(matches.random().id) }
            }
        }
        LazyVerticalGrid(
            columns(), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (lib.favorites.isEmpty()) {
                wide("empty") {
                    EmptyMessage(Symbol.Heart, "Здесь будут ваши рецепты", "Нажмите на сердце рядом с коктейлем, чтобы сохранить его.",
                        "Открыть каталог") { session.go(Tab.Browse) }
                }
            } else {
                wide("search") { SearchField(query, "Поиск в избранном", Modifier.fillMaxWidth()) { query = it } }
                if (lib.bar.isNotEmpty()) wide("bar") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice("Все", !byBar) { byBar = false }
                        Choice("Из моего бара", byBar, Symbol.Bottles) { byBar = true }
                    }
                }
                if (matches.isEmpty()) wide("none") {
                    EmptyMessage(Symbol.Search, "Нет совпадений", "Снимите ограничения, чтобы увидеть все сохранённые коктейли.",
                        "Показать все") { byBar = false; query = "" }
                }
                recipes(matches)
            }
        }
    }
}
