package dev.rodip.pocketshaker

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = SystemBarStyle.auto(TRANSPARENT, android.graphics.Color.DKGRAY))
        setContent { ShakerTheme { PocketShaker() } }
    }
}

enum class Tab(val title: String, val icon: Symbol) {
    Browse("Коктейли", Symbol.Cocktail), Bar("Мой бар", Symbol.Bottles),
    Favorites("Избранное", Symbol.Heart), Shopping("Покупки", Symbol.Bag)
}

/** The four main sections keep independent query, facet and scroll state. */
class Session(
    val data: Catalog,
    val model: ShakerModel,
    val go: (Tab) -> Unit,
    val back: () -> Unit,
    private val open: (String) -> Unit,
) {
    fun recipe(id: Int) = open("recipe/$id")
    fun ingredient(id: Int) = open("ingredient/$id")
    fun browseIngredients() = open("ingredients")
    fun bartenders() = open("authors")
    fun author(person: Bartender) = open("author/${person.slug}")
    fun editBar() = open("select")
}

val LocalSession = staticCompositionLocalOf<Session> { error("Missing Pocket Shaker session") }

@Composable
fun PocketShaker(model: ShakerModel = viewModel()) {
    val data = model.catalog
    ReportDrawnWhen { data != null || model.loadError }
    Surface(Modifier.fillMaxSize(), color = Paper) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            when {
                model.loadError -> EmptyMessage(
                    Symbol.Book, "Каталог не открылся", "Попробуйте загрузить рецепты ещё раз.",
                    "Повторить", model::load
                )
                data == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.brand), null, Modifier.size(68.dp))
                    Spacer(Modifier.height(15.dp))
                    Text(stringResource(R.string.app_name), style = heading(22))
                    Spacer(Modifier.height(6.dp))
                    Text("Открываем каталог…", style = body(14), color = Muted)
                }
                else -> Navigation(data, model)
            }
        }
    }
}

@Composable
private fun Navigation(catalog: Catalog, model: ShakerModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.Browse) }
    var screens by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val holder = rememberSaveableStateHolder()
    fun pageKey(index: Int) = "$index:${screens[index]}"
    val session = remember(catalog, model, holder) {
        Session(catalog, model,
            go = { target ->
                screens.indices.forEach { holder.removeState(pageKey(it)) }
                screens = emptyList()
                tab = target
            },
            back = {
                if (screens.isNotEmpty()) {
                    holder.removeState(pageKey(screens.lastIndex))
                    screens = screens.dropLast(1)
                } else tab = Tab.Browse
            },
            open = { screens = screens + it }
        )
    }
    BackHandler(enabled = screens.isNotEmpty() || tab != Tab.Browse, onBack = session.back)
    val page = screens.lastOrNull()
    val key = if (page == null) tab.name else pageKey(screens.lastIndex)
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    CompositionLocalProvider(LocalSession provides session) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).widthIn(max = PageWidth).fillMaxWidth()) {
                holder.SaveableStateProvider(key) {
                    when (page?.substringBefore('/')) {
                        "recipe" -> RecipeScreen(catalog.byId.getValue(page.substringAfter('/').toInt()))
                        "ingredient" -> IngredientScreen(catalog.ingredients.getValue(page.substringAfter('/').toInt()))
                        "ingredients" -> IngredientsDirectory()
                        "authors" -> BartenderDirectory()
                        "author" -> BartenderScreen(catalog.authors.getValue(page.substringAfter('/')))
                        "select" -> BarPicker(editing = true)
                        else -> when (tab) {
                            Tab.Browse -> BrowseScreen()
                            Tab.Bar -> key(model.library.bar) {
                                if (model.library.bar.isEmpty()) BarPicker(editing = false) else BarResults()
                            }
                            Tab.Favorites -> FavoritesScreen()
                            Tab.Shopping -> ShoppingScreen()
                        }
                    }
                }
            }
            if (page == null && !keyboard) TabRowBar(tab, model.library.plan.isNotEmpty(), session.go)
        }
    }
}

@Composable
private fun TabRowBar(active: Tab, hasList: Boolean, change: (Tab) -> Unit) {
    HorizontalDivider(color = Line)
    Row(
        Modifier.widthIn(max = 720.dp).fillMaxWidth().selectableGroup(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (tab in Tab.entries) {
            val selected = active == tab
            val color = if (selected) Violet else Muted
            Column(
                Modifier.weight(1f).selectable(selected, role = Role.Tab) { change(tab) }
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box {
                    Glyph(if (tab == Tab.Favorites && selected) Symbol.Saved else tab.icon,
                        size = 25.dp, color = color)
                    if (hasList && tab == Tab.Shopping) {
                        Box(Modifier.align(Alignment.TopEnd).offset(3.dp).size(9.dp).background(Paper, CircleShape)
                            .padding(1.dp).background(Orange, CircleShape))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(tab.title, style = bold(12), color = color, textAlign = TextAlign.Center)
            }
        }
    }
}
