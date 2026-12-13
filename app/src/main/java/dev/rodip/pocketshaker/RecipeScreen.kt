package dev.rodip.pocketshaker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun RecipeScreen(recipe: Recipe) {
    val session = LocalSession.current
    val model = session.model
    val lib = model.library
    val ctx = LocalContext.current
    val inPlan = lib.plan[recipe.id]
    var portions by rememberSaveable { mutableIntStateOf(inPlan ?: 1) }
    var section by rememberSaveable { mutableIntStateOf(0) }
    var cooking by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val instructions = model.instructions[recipe.id] ?: Instructions.Loading
    LaunchedEffect(recipe.id) { model.fetchSteps(recipe) }
    val similar = remember(recipe) { session.data.similar(recipe) }

    if (cooking && instructions is Instructions.Ready) {
        Cooking(recipe, instructions.steps) { cooking = false }
        return
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 680.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = 26.dp)
        ) {
            item {
                Box {
                    RecipePhoto(recipe, Modifier.fillMaxWidth().aspectRatio(1.6f))
                    Row(
                        Modifier.fillMaxWidth().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Action(Symbol.Left, "Назад", color = PrintInk, background = Color.White.copy(.94f), onClick = session.back)
                        Spacer(Modifier.weight(1f))
                        Action(Symbol.Send, "Поделиться рецептом", color = PrintInk, background = Color.White.copy(.94f), size = 19.dp) {
                            share(ctx, "${recipe.name} — ${recipe.url}")
                        }
                        FavoriteAction(recipe)
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 19.dp)) {
                    Text(recipe.name, style = heading(if (recipe.name.length < 24) 26 else 22))
                    Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(recipe.en, style = body(15), color = Muted, modifier = Modifier.weight(1f))
                        if (recipe.rating > 0) {
                            Glyph(Symbol.Star, size = 17.dp, color = Color(0xFFE58D1D))
                            Text(recipe.ratingLabel, style = bold(16), modifier = Modifier.padding(horizontal = 5.dp))
                            Text("(${recipe.votes})", style = body(13), color = Muted)
                        }
                    }
                    val labels = recipe.tags.filterNot { it == recipe.name.lowercase() }.take(4)
                    Text(labels.joinToString(", ").caption(), style = body(14), color = Muted,
                        modifier = Modifier.padding(top = 6.dp))
                    recipe.author?.let { author ->
                        Row(Modifier.fillMaxWidth().clickable { session.author(author) }.heightIn(min = 45.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(listOf(author.name, author.city).filter(String::isNotBlank).joinToString(", "),
                                style = bold(14), color = Violet, modifier = Modifier.weight(1f, fill = false))
                            Glyph(Symbol.Right, Modifier.padding(start = 6.dp), size = 14.dp, color = Violet)
                        }
                    }
                    if (lib.bar.isNotEmpty() && recipe.alcohol.isNotEmpty()) {
                        val missing = recipe.alcohol.filterNot { it.id in lib.bar }
                        Row(
                            Modifier.padding(top = 12.dp).fillMaxWidth().clip(Control)
                                .background(if (missing.isEmpty()) Mint else Mist)
                                .clickable(onClick = session::editBar).padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Glyph(if (missing.isEmpty()) Symbol.Check else Symbol.Bottles,
                                color = if (missing.isEmpty()) Pine else Ink, size = 19.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(if (missing.isEmpty()) "Весь алкоголь есть в баре"
                            else "Нужно добавить в бар — " + missing.joinToString(", ") { it.name.lowercase() },
                                style = bold(14), color = if (missing.isEmpty()) Pine else Ink, modifier = Modifier.weight(1f))
                            Glyph(Symbol.Right, size = 16.dp, color = Muted)
                        }
                    }
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(start = Edge, end = Edge, top = 14.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val sections = listOfNotNull("Состав", "Приготовление", "Инвентарь".takeIf { recipe.tools.isNotEmpty() })
                    itemsIndexed(sections) { index, title ->
                        Choice(title, section == index) { section = index }
                    }
                }
            }
            when (section) {
                0 -> {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Порции", style = bold(18), modifier = Modifier.weight(1f))
                            Quantity(portions, { portions = it })
                        }
                    }
                    items(recipe.parts) { measure ->
                        val product = measure.ingredient
                        Row(
                            Modifier.fillMaxWidth().clickable { session.ingredient(product.id) }
                                .padding(horizontal = Edge, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductImage(product, 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(product.name, style = body(15))
                                if (product.id in lib.bar) Text("Есть в баре", style = bold(12), color = Pine)
                            }
                            Text(measure.label(portions), style = bold(15), modifier = Modifier.padding(start = 8.dp))
                            Glyph(Symbol.Right, Modifier.padding(start = 6.dp), size = 14.dp, color = Muted)
                        }
                    }
                    item {
                        PrimaryButton(
                            when (inPlan) {
                                null -> "В список покупок"
                                portions -> "Открыть покупки"
                                else -> "Обновить количество"
                            }, Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 14.dp),
                            if (inPlan == portions) Symbol.Check else Symbol.Bag,
                            color = if (inPlan == portions) Pine else Ink
                        ) {
                            if (inPlan == portions) session.go(Tab.Shopping)
                            else model.setServings(recipe.id, portions)
                        }
                    }
                    item {
                        Text("Приготовление", style = heading(18), modifier = Modifier.padding(horizontal = Edge, vertical = 8.dp))
                    }
                }
                2 -> itemsIndexed(recipe.tools) { index, tool ->
                    Row(Modifier.padding(horizontal = Edge, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(if (index == 0) Symbol.Cup else Symbol.Check, size = 20.dp, color = Violet)
                        Spacer(Modifier.width(12.dp))
                        Text(tool, style = body(16))
                    }
                }
            }
            if (section != 2) {
                when (instructions) {
                    Instructions.Loading -> item {
                        Row(Modifier.fillMaxWidth().padding(Edge), verticalAlignment = Alignment.CenterVertically) {
                            Glyph(Symbol.Book, size = 22.dp, color = Violet)
                            Text("Загружаем шаги с Inshaker…", style = body(15), color = Muted,
                                modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                    Instructions.Unavailable -> item {
                        EmptyMessage(Symbol.Book, "Шаги не загрузились",
                            "Для первого открытия нужна связь с Inshaker. Состав и дозировки доступны без сети.",
                            "Попробовать ещё раз") { model.fetchSteps(recipe) }
                    }
                    is Instructions.Ready -> {
                        item {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (portions > 1) "Дозировки в шагах на одну порцию"
                                    else "${instructions.steps.size} " + instructions.steps.size.forms("шаг","шага","шагов"),
                                    style = body(14), color = Muted, modifier = Modifier.weight(1f))
                                FilledTonalButton(
                                    onClick = { cooking = true },
                                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Lilac, contentColor = Ink)
                                ) { Text("Готовить по шагам", style = bold(14)) }
                            }
                        }
                        itemsIndexed(instructions.steps) { index, step ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 9.dp)) {
                                Box(Modifier.size(27.dp).background(Lilac, CircleShape), contentAlignment = Alignment.Center) {
                                    Text((index + 1).toString(), style = bold(14))
                                }
                                Text(step, style = body(16), modifier = Modifier.weight(1f).padding(start = 12.dp, top = 2.dp))
                            }
                        }
                    }
                }
            }
            if (instructions is Instructions.Ready && instructions.about.isNotBlank()) item {
                Column(Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 12.dp)) {
                    HorizontalDivider(color = Line)
                    Row(
                        Modifier.fillMaxWidth().clickable { showAbout = !showAbout }.heightIn(min = 55.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("О коктейле", style = heading(17), modifier = Modifier.weight(1f))
                        Glyph(Symbol.Down, Modifier.rotate(if (showAbout) 180f else 0f), size = 19.dp, color = Violet)
                    }
                    if (showAbout) Text(instructions.about, style = body(16))
                }
            }
            item {
                TextButton(onClick = { openSource(ctx, recipe.url) }, modifier = Modifier.padding(start = 6.dp, top = 5.dp)) {
                    Text("Оригинал на Inshaker")
                    Glyph(Symbol.Share, Modifier.padding(start = 6.dp), size = 16.dp)
                }
            }
            if (similar.isNotEmpty()) item {
                Text("Похожие коктейли", style = heading(18), modifier = Modifier.padding(horizontal = Edge, vertical = 14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = Edge)) {
                    items(similar, key = { it.id }) { item -> RecipeCard(item, Modifier.width(166.dp)) }
                }
            }
        }
    }
}

@Composable
private fun Cooking(recipe: Recipe, steps: List<String>, close: () -> Unit) {
    val view = LocalView.current
    val pager = rememberPagerState(pageCount = { steps.size })
    val scope = rememberCoroutineScope()
    val step = pager.currentPage
    BackHandler(onBack = close)
    DisposableEffect(view) {
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
    Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
        TitleBar("Приготовление") { Action(Symbol.Close, "Закрыть шаги", onClick = close) }
        Column(Modifier.padding(horizontal = Edge)) {
            Text(recipe.name, style = bold(17), maxLines = 2)
            Spacer(Modifier.height(15.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                steps.indices.forEach {
                    Box(Modifier.height(5.dp).weight(1f).background(if (it <= step) Violet else Line, CircleShape))
                }
            }
        }
        HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f)) { i ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("Шаг ${i+1} из ${steps.size}", style = heading(18), color = Violet)
                Spacer(Modifier.height(20.dp))
                Text(steps[i], style = bold(26))
                Spacer(Modifier.height(18.dp))
                Text("На одну порцию", style = body(14), color = Muted)
            }
        }
        BottomAction {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Action(Symbol.Left, "Предыдущий шаг", enabled = step > 0, background = Mist) {
                    scope.launch { pager.animateScrollToPage((step - 1).coerceAtLeast(0)) }
                }
                Spacer(Modifier.width(12.dp))
                PrimaryButton(if (step == steps.lastIndex) "Готово" else "Дальше", Modifier.weight(1f)) {
                    if (step == steps.lastIndex) close() else scope.launch { pager.animateScrollToPage(step + 1) }
                }
            }
        }
    }
}
