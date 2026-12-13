package dev.rodip.pocketshaker

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

val Edge = 18.dp
val PageWidth = 1080.dp

fun openSource(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Установите браузер, чтобы открыть Inshaker", Toast.LENGTH_LONG).show()
    }
}

fun share(context: Context, message: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться"))
}

@Composable
fun PrimaryButton(
    label: String, modifier: Modifier = Modifier, icon: Symbol? = null,
    enabled: Boolean = true, color: Color = Ink, onClick: () -> Unit
) {
    Button(
        onClick = onClick, modifier = modifier.heightIn(min = 52.dp), enabled = enabled,
        shape = Control, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Paper),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)
    ) {
        if (icon != null) {
            Glyph(icon, size = 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = bold(16), textAlign = TextAlign.Center)
    }
}

@Composable
fun SearchField(
    text: String, hint: String, modifier: Modifier = Modifier, onChange: (String) -> Unit
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = text, onValueChange = { onChange(it.take(100)) },
        modifier = modifier.heightIn(min = 50.dp)
            .background(Mist, Control)
            .then(if (focused) Modifier.border(1.5.dp, Violet, Control) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = hint },
        textStyle = body(16).copy(color = Ink),
        cursorBrush = SolidColor(Violet), singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { field ->
            Row(Modifier.padding(start = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Symbol.Search, color = Muted, size = 21.dp)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).padding(vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Text(hint, color = Muted, style = body(15), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    field()
                }
                if (text.isNotEmpty()) {
                    Action(Symbol.Close, "Очистить поиск", size = 19.dp) { onChange("") }
                } else Spacer(Modifier.width(12.dp))
            }
        }
    )
}

@Composable
fun Choice(
    label: String, selected: Boolean = false, symbol: Symbol? = null,
    selectedColor: Color = Ink, count: Int? = null, onClick: () -> Unit,
) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (selected) "Выбрано" else "Не выбрано" },
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .background(if (selected) selectedColor else Color.Transparent, CircleShape)
                .then(if (selected) Modifier else Modifier.border(1.dp, Line, CircleShape))
                .padding(horizontal = 15.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val color = if (selected) Paper else Ink
            if (symbol != null) {
                Glyph(symbol, color = color, size = 16.dp)
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = bold(14), color = color)
            if (count != null) {
                Spacer(Modifier.width(6.dp))
                Text(count.toString(), style = bold(12), color = color,
                    modifier = Modifier.background(if (selected) Paper.copy(.20f) else Mist, CircleShape)
                        .padding(horizontal = 6.dp, vertical = 1.dp))
            }
        }
    }
}

@Composable
fun TitleBar(
    title: String, onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = if (onBack == null) Edge else 4.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) Action(Symbol.Left, "Назад", onClick = onBack)
        Text(title, style = heading(if (title.length > 12) 19 else 23), modifier = Modifier.weight(1f).padding(vertical = 9.dp))
        actions()
    }
}

@Composable
fun BottomAction(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Paper), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = Line)
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = Edge, vertical = 12.dp), content = content)
    }
}

@Composable
fun EmptyMessage(
    icon: Symbol, title: String, message: String,
    button: String? = null, onClick: () -> Unit = {}
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Glyph(icon, Modifier.background(Lilac, CircleShape).padding(19.dp), color = Ink, size = 34.dp)
        Spacer(Modifier.height(18.dp))
        Text(title, style = heading(19), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(message, style = body(), color = Muted, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 360.dp))
        if (button != null) {
            Spacer(Modifier.height(22.dp))
            PrimaryButton(button, onClick = onClick)
        }
    }
}

@Composable
fun ProductImage(ingredient: Ingredient, size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Mist), contentAlignment = Alignment.Center) {
        Glyph(if (ingredient.alcohol) Symbol.Bottles else Symbol.Cup, color = Muted, size = size * .5f)
        if (ingredient.icon.isNotBlank()) {
            AsyncImage(
                SOURCE + ingredient.icon, null, modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
fun SelectionMark(selected: Boolean, exclude: Boolean = false) {
    val color = when {
        exclude -> Berry
        selected -> Violet
        else -> Color.Transparent
    }
    Box(
        Modifier.size(26.dp).background(color, CircleShape)
            .then(if (!selected && !exclude) Modifier.border(1.5.dp, Color(0xFFC6BFD1), CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (selected || exclude) Glyph(if (exclude) Symbol.Minus else Symbol.Check, size = 17.dp, color = Paper)
    }
}

@Composable
fun Quantity(
    count: Int, onUpdate: (Int) -> Unit, allowDelete: Boolean = false, label: String = "Порции"
) {
    Row(
        Modifier.background(Mist, CircleShape).semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically
    ) {
        val delete = allowDelete && count == 1
        Action(
            if (delete) Symbol.Trash else Symbol.Minus,
            if (delete) "Убрать из покупок" else "Уменьшить число порций",
            color = if (delete) Berry else Ink, size = 18.dp, enabled = count > 1 || allowDelete
        ) { onUpdate(count - 1) }
        Text(count.toString(), style = bold(16), textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 18.dp))
        Action(Symbol.Plus, "Увеличить число порций", enabled = count < 99, size = 18.dp) { onUpdate(count + 1) }
    }
}

@Composable
fun HomeBarPrint(bar: Set<Int>, count: Int, onClick: () -> Unit) {
    val exists = bar.isNotEmpty()
    val title = if (exists) "Мой бар" else "Что смешать?"
    val hint = if (exists) {
        if (count > 0) "${count.drinks()} по вашему выбору" else "Добавьте ещё бутылку"
    } else "Выберите алкоголь,\nкоторый есть дома"
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Lilac)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        val compact = maxWidth < 322.dp
        val wide = maxWidth > 530.dp
        val artWidth = if (wide) 218.dp else maxWidth * .50f
        Image(
            painterResource(R.drawable.bar_print), null,
            Modifier.align(Alignment.BottomEnd).width(artWidth).offset(x = if (compact) 18.dp else 4.dp, y = 4.dp),
            contentScale = ContentScale.FillWidth
        )
        Column(
            Modifier.padding(start = if (compact) 15.dp else 20.dp, top = 19.dp, bottom = 17.dp)
                .widthIn(max = maxWidth * if (wide) .60f else .57f)
        ) {
            Text(title, style = heading(if (compact) 16 else if (wide) 25 else 19), color = Ink)
            Spacer(Modifier.height(6.dp))
            Text(hint, style = body(if (compact) 13 else 14), color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.background(Ink, CircleShape).padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (exists) "Открыть бар" else "Выбрать алкоголь",
                    style = bold(if (compact) 13 else 14), color = Paper
                )
            }
        }
    }
}
