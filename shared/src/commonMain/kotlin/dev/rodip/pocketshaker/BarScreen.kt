package dev.rodip.pocketshaker

import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private fun family(item: Ingredient): String {
    val name = item.name.key()
    fun contains(vararg tokens: String) = tokens.any { it in name }
    return when {
        name.startsWith("домашн") || contains("тинктура", "обогащенный") -> "Домашние"
        item.id in setOf(312, 376, 822, 827) -> "Биттеры"
        item.id in setOf(172, 350, 818, 856, 910) -> "Ликёры"
        item.id in setOf(241, 825, 1031) -> "Вино и вермут"
        contains("биттер", "амаро", "апероль", "бальзам", "аперитив", "кампари", "фернет", "чинар", "бехеровка") -> "Биттеры"
        contains("ликер", "трипл сек", "шартрез", "самбука", "амаретто", "бенедиктин",
            "лимончелло", "айриш крим", "гальяно", "драмбуи", "южный комфорт") -> "Ликёры"
        contains("вино", "просекко", "шампанск", "вермут", "портвейн", "херес", "кава ", "мадера", "игристое", "лилле") -> "Вино и вермут"
        contains("пиво", "эль", "сидр", "лагер", "стаут") -> "Пиво и сидр"
        else -> "Крепкий"
    }
}

@Composable
fun BarPicker(editing: Boolean) {
    val session = LocalSession.current
    val lib = session.model.library
    var chosen by rememberSaveable { mutableStateOf(lib.bar) }
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("Все") }
    val catalog = session.data
    val options = remember(catalog) {
        val groups = catalog.bottles.groupBy(::family)
        listOf("Крепкий", "Ликёры", "Вино и вермут", "Биттеры", "Пиво и сидр", "Домашние")
            .filter { it in groups }.associateWith { groups.getValue(it) }
    }
    val focus = LocalFocusManager.current
    val list = remember(query, group, chosen) {
        val q = query.key()
        when {
            q.isNotEmpty() -> catalog.bottles.matching(q)
            group == "Выбрано" -> catalog.bottles.filter { it.id in chosen }
            else -> options[group] ?: catalog.bottles
        }
    }
    val count = remember(chosen) { catalog.cocktails.count { it.available(chosen) } }
    BackHandler(query.isNotEmpty()) { query = ""; focus.clearFocus() }
    val clear: @Composable () -> Unit = {
        if (chosen.isNotEmpty()) TextButton(onClick = { chosen = emptySet(); group = "Все" }) {
            Text("Снять все")
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val short = maxHeight < 485.dp * LocalDensity.current.fontScale
        val tiny = maxHeight < 225.dp
        val title = if (editing) "Алкоголь" else "Мой бар"
        Column(Modifier.fillMaxSize()) {
            if (!short) {
                TitleBar(title, if (editing) session.back else null) { clear() }
                Text(
                    "Отметьте, какой алкоголь есть дома. Остальные ингредиенты покажем отдельно.",
                    color = Muted, style = body(), modifier = Modifier.padding(horizontal = Edge).widthIn(max = 590.dp)
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = if (short) 6.dp else 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (short && editing) Action(Symbol.Left, "Назад", onClick = session.back)
                if (short && this@BoxWithConstraints.maxWidth > 540.dp) Text(title, style = heading(18), modifier = Modifier.padding(end = 16.dp))
                SearchField(query, "Например, джин или ром", Modifier.weight(1f)) { query = it }
                if (short && this@BoxWithConstraints.maxWidth > 440.dp) clear()
            }
            if (query.isBlank() && !tiny) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(horizontal = Edge)) {
                    items(listOf("Все", "Выбрано") + options.keys, key = { it }) { option ->
                        Choice(option, option == group, count = if (option == "Выбрано") chosen.size else null) { group = option }
                    }
                }
            }
            if (!short && chosen.isNotEmpty() && group != "Выбрано" && query.isBlank()) {
                LazyRow(
                    Modifier.padding(top = 5.dp), contentPadding = PaddingValues(horizontal = Edge),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(chosen.toList().asReversed(), key = { it }) { id ->
                        SelectedBottle(catalog.ingredients.getValue(id)) { chosen = chosen - id }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            key(query, group) {
                LazyVerticalGrid(GridCells.Adaptive(315.dp), Modifier.weight(1f).fillMaxWidth()) {
                    if (list.isEmpty()) wide("empty") {
                        if (group == "Выбрано" && query.isBlank()) {
                            EmptyMessage(Symbol.Bottles, "В баре пока пусто", "Добавьте хотя бы одну бутылку.", "Весь алкоголь") { group = "Все" }
                        } else {
                            EmptyMessage(Symbol.Search, "Не нашли алкоголь", "Попробуйте название напитка без бренда.", "Очистить поиск") { query = "" }
                        }
                    }
                    items(list, key = { it.id }) { ingredient ->
                        val present = ingredient.id in chosen
                        ProductRow(ingredient, selected = present, onClick = {
                            chosen = chosen.toggle(ingredient.id)
                        }) { SelectionMark(present) }
                    }
                }
            }
            if (!tiny) BottomAction {
                if (count == 0 && chosen.isNotEmpty() && !short) {
                    Text("Для точного совпадения нужен ещё алкоголь.", style = body(13), color = Muted,
                        modifier = Modifier.padding(bottom = 8.dp))
                }
                PrimaryButton(
                    when {
                        chosen.isEmpty() && editing -> "Очистить бар"
                        chosen.isEmpty() -> "Выберите алкоголь"
                        count == 0 -> "Сохранить выбор"
                        else -> "Показать ${count.drinks()}"
                    },
                    Modifier.fillMaxWidth().testTag("save-bar"), enabled = chosen.isNotEmpty() || editing
                ) {
                    focus.clearFocus()
                    session.model.setBar(chosen)
                    if (editing) session.back()
                }
            }
        }
    }
}

@Composable
private fun SelectedBottle(item: Ingredient, onRemove: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(Lilac).clickable(onClickLabel = "Убрать ${item.name}", onClick = onRemove)
            .padding(start = 11.dp, end = 9.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(item.name, style = bold(13), color = Ink)
        Spacer(Modifier.width(6.dp))
        Glyph(Symbol.Close, size = 16.dp, color = Ink)
    }
}

@Composable
fun ProductRow(
    item: Ingredient, selected: Boolean? = null, onClick: () -> Unit, end: @Composable () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().testTag("product-${item.id}").clickable(role = if (selected == null) Role.Button else Role.Checkbox, onClick = onClick)
            .then(if (selected == null) Modifier else Modifier.semantics {
                stateDescription = if (selected) "Выбрано" else "Не выбрано"
            }).padding(horizontal = Edge, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        ProductImage(item, 46.dp)
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(item.name, style = bold(16), color = if (selected == true) Violet else Ink)
            val note = when (item.id) {
                47 -> "Кампари"
                54 -> "Куантро"
                55 -> "Калуа"
                else -> item.brand
            }
            Text(if (note.isBlank()) item.uses.drinks() else "$note, ${item.uses.drinks()}",
                style = body(13), color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        end()
    }
}

@Composable
fun BarResults() {
    val session = LocalSession.current
    val catalog = session.data
    val bar = session.model.library.bar
    val ready = remember(bar) { catalog.cocktails.filter { it.available(bar) } }
    val near = remember(bar) { catalog.cocktails.filter { it.missingOne(bar) != null } }
    val byBottle = remember(bar) {
        near.groupBy { requireNotNull(it.missingOne(bar)).id }.entries.sortedByDescending { it.value.size }
            .associate { it.key to it.value }
    }
    var bottle by rememberSaveable(bar) { mutableStateOf<Int?>(null) }
    var showNear by rememberSaveable(bar) { mutableStateOf(ready.isEmpty() && near.isNotEmpty()) }
    var query by rememberSaveable { mutableStateOf("") }
    var filters by rememberSaveable(stateSaver = filterSaver) { mutableStateOf(Filters()) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val source = if (showNear) byBottle[bottle] ?: near else ready
    val result = remember(source, query, filters) { catalog.search(source, query, filters) }
    val state = rememberLazyGridState()
    BackHandler(!showFilters && (query.isNotEmpty() || filters.size > 0 || (showNear && bottle != null))) {
        when {
            query.isNotEmpty() -> query = ""
            filters.size > 0 -> filters = Filters()
            else -> bottle = null
        }
    }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Мой бар") {
            TextButton(onClick = session::editBar) {
                Glyph(Symbol.Edit, size = 17.dp)
                Spacer(Modifier.width(7.dp))
                Text("Изменить")
            }
        }
        LazyVerticalGrid(
            columns(), state = state, horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 24.dp)
        ) {
            wide("selection") {
                Row(
                    Modifier.fillMaxWidth().clip(Control).background(Lilac).clickable(onClick = session::editBar)
                        .padding(16.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(bar.size.bottles(), style = heading(17))
                        Spacer(Modifier.height(4.dp))
                        Text(bar.joinToString(", ") { catalog.ingredients.getValue(it).name.lowercase() }.caption(),
                            maxLines = 3, overflow = TextOverflow.Ellipsis, style = body(14))
                    }
                    Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                        bar.take(3).forEach {
                            Box(Modifier.background(Lilac, CircleShape).padding(2.dp)) {
                                ProductImage(catalog.ingredients.getValue(it), 42.dp)
                            }
                        }
                    }
                }
            }
            wide("modes") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item { Choice("Подходят", !showNear, count = ready.size) { showNear = false } }
                    item { Choice("Не хватает одной", showNear, count = near.size) { showNear = true } }
                }
            }
            wide("hint") {
                Text(
                    if (showNear) "Выберите бутылку, чтобы увидеть, какие коктейли она добавит."
                    else "Весь алкоголь уже есть. Под фото указано, что ещё понадобится.",
                    style = body(14), color = Muted
                )
            }
            if (showNear && byBottle.isNotEmpty()) wide("missing") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item { Choice("Все", bottle == null, selectedColor = Violet) { bottle = null } }
                    items(byBottle.keys.toList(), key = { it }) { id ->
                        Choice(catalog.ingredients.getValue(id).name, bottle == id,
                            count = byBottle.getValue(id).size, selectedColor = Violet) {
                            bottle = if (bottle == id) null else id
                        }
                    }
                }
            }
            if (source.isNotEmpty()) {
                wide("query") {
                    SearchWithFilters(query, "Поиск по подборке", filters,
                        onQuery = { query = it }, onFilters = { showFilters = true })
                }
                if (filters.size > 0) wide("filters") { FilterSummary(filters) { filters = it } }
                if (query.isNotBlank() || filters.size > 0 || filters.order != Order.Popular) wide("matches") {
                    ResultHeading(result.size, filters.order) { filters = filters.copy(order = it) }
                }
            }
            if (result.isEmpty()) wide("empty") {
                if (source.isNotEmpty()) {
                    EmptyMessage(Symbol.Search, "Нет совпадений", "Измените запрос или снимите фильтры.", "Сбросить поиск") {
                        query = ""
                        filters = Filters()
                    }
                } else EmptyMessage(
                    Symbol.Bottles, if (showNear) "Близких совпадений нет" else "Нужно больше ингредиентов",
                    if (showNear) "Коктейлей, для которых не хватает одной бутылки, пока нет."
                    else "Добавьте другой алкоголь или посмотрите, какой бутылки не хватает.",
                    "Изменить бар", session::editBar
                )
            }
            recipes(result, barView = true)
        }
    }
    if (showFilters) {
        FilterSheet(filters, query, source, onClose = { showFilters = false }) {
            filters = it
            showFilters = false
        }
    }
}
