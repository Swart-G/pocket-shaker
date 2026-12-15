package dev.rodip.pocketshaker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
private fun Monogram(person: Bartender, size: Dp) {
    val initials = person.name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
    val mint = person.slug.hashCode() % 2 == 0
    Box(Modifier.size(size).background(if (mint) Mint else Lilac, CircleShape), contentAlignment = Alignment.Center) {
        Text(initials, style = heading(if (size > 48.dp) 19 else 14), color = if (mint) Pine else Violet)
    }
}

@Composable
fun BartenderDirectory() {
    val session = LocalSession.current
    val data = session.data
    var query by rememberSaveable { mutableStateOf("") }
    val people = remember(data, query) {
        val words = query.key().split(' ')
        data.authors.values.filter { author -> words.all { it in author.index } }.sortedBy { it.index }
    }
    BackHandler(query.isNotEmpty()) { query = "" }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Бармены", session.back)
        SearchField(query, "Имя или город", Modifier.fillMaxWidth().padding(horizontal = Edge)) { query = it }
        Spacer(Modifier.height(10.dp))
        key(query) {
            LazyVerticalGrid(GridCells.Adaptive(315.dp), contentPadding = PaddingValues(bottom = Edge)) {
                if (people.isEmpty()) wide("empty") {
                    EmptyMessage(Symbol.Search, "Нет совпадений", "Попробуйте другое имя или город.",
                        "Очистить поиск") { query = "" }
                }
                items(people, key = { it.slug }) { author ->
                    Row(
                        Modifier.fillMaxWidth().clickable { session.author(author) }
                            .padding(horizontal = Edge, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Monogram(author, 44.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(author.name, style = bold(16))
                            val count = data.byAuthor.getValue(author.slug).size.drinks()
                            Text(listOf(author.city, count).filter(String::isNotBlank).joinToString(", "),
                                style = body(14), color = Muted)
                        }
                        Glyph(Symbol.Right, size = 17.dp, color = Muted)
                    }
                }
            }
        }
    }
}

@Composable
fun BartenderScreen(author: Bartender) {
    val session = LocalSession.current
    val context = LocalContext.current
    var order by rememberSaveable { mutableStateOf(Order.Popular) }
    val recipes = remember(author, order) {
        session.data.search(session.data.byAuthor.getValue(author.slug), filters = Filters(order = order))
    }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Бармен", session.back) {
            TextButton(onClick = { openSource(context, author.url) }) {
                Text("Inshaker")
                Glyph(Symbol.Share, Modifier.padding(start = 6.dp), size = 15.dp)
            }
        }
        LazyVerticalGrid(
            columns(), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            wide("author") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Monogram(author, 66.dp)
                    Column {
                        Text(author.name, style = heading(20))
                        if (author.city.isNotBlank()) Text(author.city, style = body(15), color = Muted)
                    }
                }
            }
            wide("count") { ResultHeading(recipes.size, order) { order = it } }
            recipes(recipes)
        }
    }
}
