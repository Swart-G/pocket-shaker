package dev.rodip.pocketshaker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

@Composable
fun ShoppingScreen() {
    val session = LocalSession.current
    val model = session.model
    val lib = model.library
    val data = session.data
    val ctx = LocalContext.current
    val cart = remember(lib.plan) { data.shoppingList(lib.plan) }
    var hideBar by rememberSaveable { mutableStateOf(true) }
    val products = if (hideBar) cart.filterNot { it.ingredient.id in lib.bar } else cart
    val remaining = products.filterNot { it.key in lib.bought }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Покупки") {
            if (cart.isNotEmpty()) {
                Action(Symbol.Send, "Поделиться списком", enabled = remaining.isNotEmpty()) {
                    share(ctx, "Покупки для коктейлей\n" + remaining.joinToString("\n") { "${it.ingredient.name} — ${it.label()}" })
                }
                Action(Symbol.Trash, "Очистить список покупок") { showDialog = true }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 26.dp)) {
            if (cart.isEmpty()) {
                item {
                    EmptyMessage(Symbol.Bag, "Список покупок пуст", "Выберите порции в рецептах и добавьте их в покупки. Мы сложим количество каждого ингредиента.",
                        "Выбрать коктейли") { session.go(Tab.Browse) }
                }
            } else {
                item {
                    Text("Меню", style = heading(18), modifier = Modifier.padding(horizontal = Edge, vertical = 10.dp))
                }
                items(lib.plan.keys.toList(), key = { "menu$it" }) { id ->
                    val recipe = data.byId.getValue(id)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { session.recipe(id) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RecipePhoto(recipe, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
                            Column(Modifier.padding(horizontal = 10.dp)) {
                                Text(recipe.name, style = bold(15))
                                Text(lib.plan.getValue(id).portions(), style = body(13), color = Muted)
                            }
                        }
                        Quantity(lib.plan.getValue(id), { model.setServings(id, it) }, allowDelete = true, label = recipe.name)
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 12.dp, bottom = 16.dp)
                            .clip(Control).background(Lilac).clickable { session.go(Tab.Browse) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                    ) {
                        Glyph(Symbol.Plus, size = 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Добавить коктейль", style = bold(15))
                    }
                }
                item {
                    HorizontalDivider(color = Line)
                    Row(Modifier.fillMaxWidth().padding(Edge), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ингредиенты", style = heading(18), modifier = Modifier.weight(1f))
                        Text("${products.size - remaining.size} из ${products.size}", style = bold(14), color = Muted)
                    }
                    val owned = cart.count { it.ingredient.id in lib.bar }
                    if (owned > 0) {
                        Row(
                            Modifier.fillMaxWidth().clickable { hideBar = !hideBar }
                                .padding(horizontal = Edge).padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Скрыть алкоголь из бара", style = bold(15))
                                Text("Объём в бутылках не учитывается", style = body(13), color = Muted)
                            }
                            Switch(hideBar, onCheckedChange = { hideBar = it })
                        }
                    }
                }
                items(products, key = { it.key }) { amount ->
                    val checked = amount.key in lib.bought
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { model.toggleBought(amount.key) }
                            .semantics { stateDescription = if (checked) "Куплено" else "Нужно купить" }
                            .padding(horizontal = Edge, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectionMark(checked)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(amount.ingredient.name, style = body(16), color = if (checked) Muted else Ink,
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None)
                            if (amount.ingredient.id in lib.bar) Text("Есть в баре", style = bold(12), color = Pine)
                        }
                        Text(amount.label(), style = bold(15), color = if (checked) Muted else Ink)
                    }
                }
                if (remaining.isEmpty()) item {
                    Text(if (products.isEmpty()) "Все ингредиенты есть в баре" else "Всё куплено",
                        style = bold(17), color = Pine, modifier = Modifier.padding(Edge))
                }
            }
        }
    }
    if (showDialog) AlertDialog(
        onDismissRequest = { showDialog = false },
        title = { Text("Очистить покупки?", style = heading(19)) },
        text = { Text("Список ингредиентов и меню будут удалены. Бар и избранное сохранятся.") },
        confirmButton = { TextButton({ model.clearPlan(); showDialog = false }) { Text("Очистить", color = Berry) } },
        dismissButton = { TextButton({ showDialog = false }) { Text("Отмена") } }
    )
}
