package dev.rodip.pocketshaker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val quick = linkedMapOf(
    "" to "Все", "классика" to "Классика", "простые" to "Простые", "лонги" to "Лонги",
    "безалкогольные" to "Без алкоголя", "шоты" to "Шоты", "на компанию" to "На компанию",
    "кислые" to "Кислые", "сладкие" to "Сладкие"
)

internal val filterSaver = listSaver<Filters, String>(
    save = { listOf(it.order.name, it.tags.joinToString(","), it.include.joinToString(","), it.exclude.joinToString(",")) },
    restore = { saved ->
        fun ids(i: Int) = saved[i].split(',').mapNotNull { it.toIntOrNull() }.toSet()
        Filters(saved[1].split(',').filter { it.isNotBlank() }.toSet(), ids(2), ids(3), Order.valueOf(saved[0]))
    }
)

@Composable
fun BrowseScreen() {
    val session = LocalSession.current
    val catalog = session.data
    var query by rememberSaveable { mutableStateOf("") }
    var filters by rememberSaveable(stateSaver = filterSaver) { mutableStateOf(Filters()) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val results = remember(query, filters, catalog) { catalog.search(query = query, filters = filters) }
    val bar = session.model.library.bar
    val count = remember(bar) { catalog.cocktails.count { it.available(bar) } }
    val focus = LocalFocusManager.current
    val state = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val showTop by remember { derivedStateOf { state.firstVisibleItemIndex >= 5 } }
    val home = filters.size == 0 && query.isBlank()
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360
    BackHandler(!home && !showFilters) {
        if (query.isNotEmpty()) { query = ""; focus.clearFocus() }
        else filters = Filters()
    }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns(), state = state, horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(start = Edge, end = Edge, top = 6.dp, bottom = 22.dp),
        ) {
            wide("brand") {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.brand), null, modifier = Modifier.size(35.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.app_name), style = heading(if (compact) 16 else 19), modifier = Modifier.weight(1f))
                    Action(Symbol.Book, "Справочник ингредиентов", onClick = session::browseIngredients)
                    Action(Symbol.Dice, "Случайный коктейль", color = Violet, background = Lilac, enabled = results.isNotEmpty()) {
                        results.randomOrNull()?.let { session.recipe(it.id) }
                    }
                }
            }
            wide("search") {
                SearchWithFilters(query, if (compact) "Найти коктейль" else "Коктейль или ингредиент",
                    filters, onQuery = { query = it }, onFilters = { showFilters = true })
            }
            if (home) wide("bar") { HomeBarPrint(bar, count) { session.go(Tab.Bar) } }
            wide("quick") {
                if (filters.size == 0 || (filters.size == 1 && filters.tags.singleOrNull() in quick.keys)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(quick.keys.toList(), key = { it }) { tag ->
                            val selected = if (tag.isEmpty()) filters.size == 0 else tag in filters.tags
                            Choice(quick.getValue(tag), selected) {
                                filters = filters.copy(tags = if (selected || tag.isEmpty()) emptySet() else setOf(tag))
                            }
                        }
                    }
                } else FilterSummary(filters) { filters = it }
            }
            if (!home || filters.order != Order.Popular) wide("matches") {
                ResultHeading(results.size, filters.order) { filters = filters.copy(order = it) }
            }
            if (results.isEmpty()) wide("none") {
                val close = remember(query, filters) { catalog.suggestion(query, catalog.search(filters = filters)) }
                if (close != null) {
                    EmptyMessage(Symbol.Search, "Возможно, ${close.name}?", "Точных совпадений нет.",
                        "Открыть рецепт") { session.recipe(close.id) }
                } else {
                    EmptyMessage(Symbol.Search, "Ничего не найдено", "Попробуйте другое название или снимите часть фильтров.",
                        "Сбросить поиск") { query = ""; filters = Filters(); focus.clearFocus() }
                }
            }
            recipes(results)
            wide("source") { SourceLink() }
        }
        if (showTop) {
            FloatingActionButton(
                { scope.launch { state.animateScrollToItem(0) } },
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(48.dp),
                shape = CircleShape, containerColor = Ink, contentColor = Paper
            ) { Glyph(Symbol.Down, Modifier.rotate(180f), description = "К началу каталога") }
        }
    }
    if (showFilters) {
        FilterSheet(filters, query, catalog.cocktails, onClose = { showFilters = false }) {
            filters = it
            showFilters = false
        }
    }
}

@Composable
internal fun SearchWithFilters(
    query: String, hint: String, filters: Filters, onQuery: (String) -> Unit, onFilters: () -> Unit
) {
    val focus = LocalFocusManager.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SearchField(query, hint, Modifier.weight(1f), onQuery)
        Box(
            Modifier.size(50.dp).clip(Control)
                .background(if (filters.size > 0) Violet else Ink).clickable(role = androidx.compose.ui.semantics.Role.Button) {
                    focus.clearFocus()
                    onFilters()
                }, contentAlignment = Alignment.Center
        ) {
            Glyph(Symbol.Sliders, color = Paper, size = 23.dp, description = "Фильтры")
        }
    }
}

@Composable
fun SourceLink() {
    val context = androidx.compose.ui.platform.LocalContext.current
    TextButton(onClick = { openSource(context, "$SOURCE/cocktails") }, modifier = Modifier.fillMaxWidth()) {
        Text("Рецепты и фото Inshaker", style = body(13), color = Muted)
        Spacer(Modifier.width(5.dp))
        Glyph(Symbol.Share, color = Muted, size = 15.dp)
    }
}

@Composable
fun ResultHeading(count: Int, order: Order, onOrder: (Order) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(count.drinks(), style = bold(16), modifier = Modifier.weight(1f))
        OrderMenu(order, onOrder = onOrder)
    }
}

@Composable
private fun OrderMenu(order: Order, onOrder: (Order) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(order.label, style = bold(13))
            Glyph(Symbol.Down, Modifier.padding(start = 4.dp), size = 15.dp)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            Order.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, style = body(15), color = if (order == option) Violet else Ink) },
                    onClick = { onOrder(option); expanded = false }
                )
            }
        }
    }
}

@Composable
internal fun FilterSummary(filters: Filters, change: (Filters) -> Unit) {
    val data = LocalSession.current.data
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        item { Choice("Сбросить") { change(Filters(order = filters.order)) } }
        items(filters.tags.toList()) { tag ->
            Choice(tag.caption(), true, Symbol.Close) { change(filters.copy(tags = filters.tags - tag)) }
        }
        items((filters.include + filters.exclude).toList()) { id ->
            val excluded = id in filters.exclude
            Choice(data.ingredients.getValue(id).name, true, Symbol.Close, if (excluded) Berry else Pine) {
                change(filters.copy(include = filters.include - id, exclude = filters.exclude - id))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheet(
    initial: Filters, query: String, source: List<Recipe>, onClose: () -> Unit, apply: (Filters) -> Unit
) {
    val data = LocalSession.current.data
    var draft by rememberSaveable(stateSaver = filterSaver) { mutableStateOf(initial) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val count = remember(source, draft, query) { data.search(source, query, draft).size }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = Paper, dragHandle = null) {
        Column(Modifier.fillMaxHeight(.93f)) {
            TitleBar(if (choosing) "Ингредиенты" else "Фильтры", onBack = if (choosing) ({ choosing = false }) else null) {
                TextButton(onClick = { draft = Filters() }) { Text("Сбросить") }
                if (!choosing) Action(Symbol.Close, "Закрыть фильтры", onClick = onClose)
            }
            if (choosing) {
                Text("Первое нажатие добавляет ингредиент, второе исключает, третье снимает фильтр.",
                    style = body(14), color = Muted, modifier = Modifier.padding(horizontal = Edge))
                SearchField(name, "Название ингредиента", Modifier.fillMaxWidth().padding(Edge)) { name = it }
                val options = remember(name) { data.products.matching(name) }
                LazyColumn(Modifier.weight(1f)) {
                    if (options.isEmpty()) item { EmptyMessage(Symbol.Search, "Нет ингредиента", "Измените запрос") }
                    items(options, key = { it.id }) { item ->
                        ProductRow(item, onClick = { draft = draft.withIngredient(item.id) }) {
                            SelectionMark(item.id in draft.include, item.id in draft.exclude)
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f), contentPadding = PaddingValues(horizontal = Edge, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        Text("Сортировка", style = bold(17))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 5.dp)) {
                            Order.entries.forEach {
                                Choice(it.label, draft.order == it, selectedColor = Violet) { draft = draft.copy(order = it) }
                            }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().clip(Control).background(Mist).clickable { choosing = true }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Ингредиенты", style = bold(16))
                                val list = (draft.include + draft.exclude).joinToString(", ") {
                                    (if (it in draft.include) "+ " else "− ") + data.ingredients.getValue(it).name
                                }
                                Text(list.ifEmpty { "Добавить или исключить" }, style = body(14), color = Muted)
                            }
                            Glyph(Symbol.Right, size = 18.dp)
                        }
                    }
                    items(data.tagOptions.entries.toList()) { (name, tags) ->
                        Text(name, style = bold(17))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                            tags.forEach { tag ->
                                Choice(tag.caption(), tag in draft.tags, selectedColor = Violet) {
                                    draft = draft.copy(tags = draft.tags.toggle(tag))
                                }
                            }
                        }
                    }
                }
            }
            BottomAction {
                PrimaryButton(
                    if (choosing) "Готово" else if (count > 0) "Показать ${count.drinks()}" else "Нет совпадений",
                    Modifier.fillMaxWidth(), enabled = choosing || count > 0
                ) { if (choosing) choosing = false else apply(draft) }
            }
        }
    }
}
