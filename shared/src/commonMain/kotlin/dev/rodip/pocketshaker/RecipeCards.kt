package dev.rodip.pocketshaker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

private val prints = listOf(
    Color(0xFFA9D7ED) to Color(0xFFE5522C),
    Color(0xFFFFC5CE) to Color(0xFFBB2138),
    Color(0xFFA6DDC5) to Color(0xFFED6C28),
    Color(0xFFFFD676) to Color(0xFFF8674A),
    Color(0xFFCCBEF7) to Color(0xFFE8425C)
)

private fun DrawScope.polygon(color: Color, vararg points: Float) {
    drawPath(Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i+1])
        close()
    }, color)
}

/** A local illustration while offline or loading. The glass comes from the actual equipment. */
@Composable
private fun GlassPrint(recipe: Recipe, modifier: Modifier) {
    val (bg, drink) = prints[recipe.id % prints.size]
    val vessel = recipe.tools.firstOrNull().orEmpty().lowercase()
    val tall = listOf("хайбол", "харрикейн", "коллинз", "слинг", "кувшин", "бутыл").any { it in vessel }
    val short = listOf("рокс", "стопка", "олд фешен", "кружка", "чашка").any { it in vessel }
    Canvas(modifier.background(bg)) {
        val scale = size.minDimension / 120f
        val milk = Color(0xFFFFF8E7)
        translate(size.width / 2f, size.height / 2f) {
            scale(scale, scale, Offset.Zero) {
                polygon(PrintInk.copy(.14f), -30f,44f, 19f,39f, 143f,8f, 135f,30f, -23f,48f)
                drawOval(PrintInk, Offset(-27f, 38f), Size(57f, 8f))
                if (short || tall) {
                    val y = if (short) -14f else -37f
                    val w = if (short) 32f else 23f
                    drawCircle(Color(0xFFFF9E22), 17f, Offset(-w+11f, y-3f))
                    drawCircle(Color(0xFFFFDA74), 13f, Offset(-w+11f, y-3f))
                    drawLine(PrintInk, Offset(10f, y+5f), Offset(35f, y-15f), 2f)
                    polygon(PrintInk, -w,y, w+3,y, w-1,43f, 3-w,42f)
                    polygon(milk, -w,y, w,y, w-4,40f, 4-w,40f)
                    polygon(drink, 3-w,y+7, w-3,y+7, w-6,34f, 6-w,34f)
                    polygon(milk.copy(.58f), 3-w,y+9, 12-w,y+9, 15-w,33f, 8-w,33f)
                    drawOval(milk, Offset(-w,y-4), Size(w*2,9f))
                    drawOval(drink, Offset(3-w,y-2), Size(w*2-6,5f))
                    polygon(milk.copy(.74f), -11f,y+2, -3f,y-9, 8f,y-3, 5f,y+2)
                    polygon(milk.copy(.5f), -6f,y+11, 6f,y+8, 11f,y+19, -2f,y+24)
                } else {
                    drawCircle(Color(0xFFFF8B17), 18f, Offset(-15f,-30f))
                    drawCircle(Color(0xFFFFDF88), 14f, Offset(-15f,-30f))
                    polygon(PrintInk, -41f,-24f,44f,-24f,4f,11f,4f,38f,22f,42f,-20f,42f,-1f,38f,-1f,11f)
                    polygon(milk,-41f,-24f,39f,-24f,1f,10f,1f,38f,18f,41f,-20f,41f,-3f,38f,-3f,10f)
                    polygon(drink,-32f,-19f,29f,-19f,-1f,8f)
                    drawOval(milk, Offset(-41f,-28f), Size(80f,8f))
                    drawOval(drink, Offset(-36f,-26f), Size(70f,5f))
                    drawLine(PrintInk, Offset(8f,-24f), Offset(34f,-45f),2f)
                    drawCircle(Color(0xFFAC1844),7f,Offset(17f,-31f))
                    drawCircle(milk,1.7f,Offset(14f,-33f))
                }
            }
        }
    }
}

@Composable
fun RecipePhoto(recipe: Recipe, modifier: Modifier = Modifier) {
    Box(modifier) {
        var visible by remember(recipe.id) { mutableStateOf(false) }
        if (!visible) GlassPrint(recipe, Modifier.matchParentSize())
        AsyncImage(
            model = SOURCE + recipe.photo, contentDescription = null, modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, onSuccess = { visible = true }, onError = { visible = false }
        )
    }
}

@Composable
fun FavoriteAction(recipe: Recipe, modifier: Modifier = Modifier) {
    val model = LocalSession.current.model
    val isFavorite = recipe.id in model.library.favorites
    Action(
        icon = if (isFavorite) Symbol.Saved else Symbol.Heart,
        label = (if (isFavorite) "Убрать из избранного" else "В избранное") + ", " + recipe.name,
        modifier = modifier.testTag("favorite-${recipe.id}"), color = if (isFavorite) HeartRed else PrintInk,
        background = Color.White.copy(alpha = .94f), size = 18.dp
    ) { model.toggleFavorite(recipe) }
}

@Composable
fun RecipeCard(recipe: Recipe, modifier: Modifier = Modifier, barView: Boolean = false) {
    val session = LocalSession.current
    val missing = if (barView) recipe.missingOne(session.model.library.bar) else null
    val isReady = !barView && recipe.available(session.model.library.bar)
    Column(
        modifier.testTag("recipe-${recipe.id}").clip(RoundedCornerShape(17.dp,17.dp,6.dp,6.dp)).clickable(role = Role.Button) {
            session.recipe(recipe.id)
        }
    ) {
        Box {
            RecipePhoto(recipe, Modifier.fillMaxWidth().aspectRatio(1.19f).clip(RoundedCornerShape(17.dp)))
            FavoriteAction(recipe, Modifier.align(Alignment.TopEnd).padding(2.dp))
        }
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                recipe.name, style = body(17, androidx.compose.ui.text.font.FontWeight.Bold), color = Ink,
                modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            if (recipe.rating > 0) {
                Row(Modifier.padding(start = 4.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(Symbol.Star, size = 13.dp, color = Color(0xFFE58D1D))
                    Spacer(Modifier.width(3.dp))
                    Text(recipe.ratingLabel, style = bold(12), color = Ink)
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        val subtitle = when {
            missing != null -> "Нужен ещё 1 ингредиент"
            isReady -> "Алкоголь есть"
            barView -> recipe.extras.joinToString(", ") { it.name.lowercase() }.caption().ifBlank { "Только алкоголь" }
            else -> recipe.tags.firstOrNull { it.startsWith("на ") && it != "на компанию" }?.caption()
                ?: if (recipe.alcohol.isEmpty()) "Без алкоголя" else recipe.alcohol.first().name
        }
        if (missing != null) {
            Row(verticalAlignment = Alignment.Top) {
                Glyph(Symbol.Plus, Modifier.padding(top = 1.dp), color = Berry, size = 16.dp, description = subtitle)
                Text(missing.name, style = bold(13), color = Berry, modifier = Modifier.padding(start = 2.dp))
            }
        } else {
            Text(subtitle, style = if (isReady) bold(13) else body(14), color = if (isReady) Pine else Muted,
                maxLines = if (barView) 3 else 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(5.dp))
    }
}

@Composable
fun columns(): GridCells {
    val width = windowWidthDp()
    val min = when {
        width < 350 -> 130.dp
        width < 500 -> 145.dp
        else -> 162.dp
    }
    return GridCells.Adaptive(min * LocalDensity.current.fontScale.coerceAtLeast(1f))
}

fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

fun LazyGridScope.recipes(items: List<Recipe>, barView: Boolean = false) {
    items(items, key = { it.id }, contentType = { "drink" }) { RecipeCard(it, barView = barView) }
}
