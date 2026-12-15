package dev.rodip.pocketshaker

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.drawToBitmap
import androidx.lifecycle.ViewModelProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ru-rRU-w390dp-h844dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PocketUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val live = System.getenv("SHAKER_LIVE") == "true"
    private val owner get() = ViewModelProvider(ui.activity)[AndroidShakerModel::class.java]
    private val model get() = owner.model
    private val app get() = owner.getApplication<android.app.Application>()

    @org.junit.After fun clearLibrary() {
        val prefs = app.getSharedPreferences("library", 0)
        check(prefs.edit().clear().commit())
        check(prefs.all.isEmpty())
        check(LibraryStore(app).load(requireNotNull(model.catalog)) == Library())
    }

    private fun start() {
        ui.waitUntil(15000) { model.catalog != null || model.loadError }
        check(!model.loadError)
        check(model.library == Library()) { "Expected empty library, found ${model.library}" }
        ui.onNodeWithText("Pocket Shaker").assertExists()
    }

    private fun picture(file: String) {
        if (live) {
            // Let Coil complete the real source requests before a visual review.
            repeat(10) { Thread.sleep(250); ui.waitForIdle() }
        }
        val bitmap = ui.runOnIdle { ui.activity.window.decorView.drawToBitmap() }
        val directory = File("build/screenshots").apply { mkdirs() }
        File(directory, "$file.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun barSelection() {
        start()
        picture("catalog")
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        picture("picker")
        val picker = ui.onNodeWithContentDescription("Например, джин или ром")
        picker.performTextInput("джин")
        ui.onNodeWithText("Лондонский сухой джин").performClick()
        ui.onNodeWithContentDescription("Очистить поиск").performClick()
        picture("picker-filled")
        ui.onNodeWithText("Показать ", substring = true).performClick()
        ui.runOnIdle { check(model.library.bar == setOf(799)) }
        picture("bar")
        ui.onNodeWithText("Джин тоник").assertExists()
        ui.onNodeWithText("Негрони").assertDoesNotExist()
        ui.onNodeWithText("Изменить").performClick()
        picker.performTextInput("вермут")
        ui.onNodeWithText("Красный вермут").performClick()
        picker.performTextReplacement("кампари")
        ui.onNodeWithText("Красный биттер").performClick()
        ui.onNodeWithText("Показать ", substring = true).performClick()
        ui.onNodeWithText("Негрони").assertExists()
        picture("bar-three")
        val saved = LibraryStore(app).load(requireNotNull(model.catalog))
        check(saved.bar == setOf(799, 36, 47)) { "Loaded $saved actual ${model.library} from ${app.getSharedPreferences("library", 0).all}" }
        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("Негрони").assertExists()
        ui.onNodeWithText("Изменить").performClick()
        ui.onNodeWithText("Снять все").performClick()
        ui.onNodeWithText("Очистить бар").performClick()
        ui.runOnIdle { check(model.library.bar.isEmpty()) }
    }

    @Test fun directoryAndMissingBottle() {
        start()
        ui.onNodeWithContentDescription("Справочник ингредиентов").performClick()
        ui.onNodeWithContentDescription("Найти ингредиент").performTextInput("сухой джин")
        ui.onNodeWithText("Лондонский сухой джин").performClick()
        ui.onNodeWithText("Добавить в бар").performClick()
        picture("ingredient")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithContentDescription("Очистить поиск").performClick()
        ui.onNodeWithContentDescription("Найти ингредиент").performTextInput("красный вермут")
        ui.onNodeWithText("Красный вермут").performClick()
        ui.onNodeWithText("Добавить в бар").performClick()
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Открыть бар").performClick()
        ui.onNodeWithText("Негрони").assertDoesNotExist()
        ui.onNodeWithText("Не хватает одной", substring = true).performClick()
        ui.onNodeWithText("Негрони").assertIsDisplayed()
        ui.onAllNodesWithText("Красный биттер")[0].assertIsDisplayed()
        picture("missing")
        ui.onNodeWithText("Изменить").performClick()
        ui.onNodeWithContentDescription("Например, джин или ром").performTextInput("кампари")
        ui.onNodeWithText("Красный биттер").performClick()
        ui.onNodeWithText("Показать 55 коктейлей").performClick()
        ui.onNodeWithText("Негрони").assertIsDisplayed()
        ui.onNodeWithText("Красный биттер").assertDoesNotExist()
    }

    @Test fun filterWithinBar() {
        start()
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        ui.onNodeWithText("Лондонский сухой джин").performClick()
        ui.onNodeWithText("Показать 44 коктейля").performClick()
        val weak = requireNotNull(model.catalog).cocktails.count {
            it.available(setOf(799)) && "слабоалкогольные" in it.tags
        }
        check(weak in 1 until 44)
        ui.onNodeWithContentDescription("Фильтры").performClick()
        ui.onNodeWithText("Слабоалкогольные").performClick()
        ui.onNodeWithText("Показать ${weak.drinks()}").performClick()
        ui.onNodeWithText(weak.drinks()).assertExists()
        ui.onNodeWithText("Джин тоник").assertExists()
        ui.onNodeWithText("Сбросить").performClick()
        ui.onNodeWithText("Джин тоник").assertIsDisplayed()
        ui.onNodeWithText("Негрони").assertDoesNotExist()
    }

    @Test fun filtersAndSearch() {
        start()
        ui.onNodeWithContentDescription("Коктейль или ингредиент").performTextInput("негрнии")
        ui.onNodeWithText("Открыть рецепт").performClick()
        ui.onNodeWithText("Negroni").assertExists()
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithContentDescription("Очистить поиск").performClick()
        ui.onNodeWithContentDescription("Фильтры").performClick()
        ui.onNodeWithText("Сначала простые").performClick()
        ui.onNodeWithText("Ингредиенты").performClick()
        val input = ui.onNodeWithContentDescription("Название ингредиента")
        input.performTextInput("сухой джин")
        ui.onNodeWithText("Лондонский сухой джин").performClick()
        input.performTextReplacement("красный биттер")
        ui.onNodeWithText("Красный биттер").performClick().performClick()
        ui.onNodeWithText("Готово").performClick()
        ui.onNodeWithText("Показать ", substring = true).performClick()
        ui.onNodeWithText("Сначала простые").assertExists()
        val search = ui.onNodeWithContentDescription("Коктейль или ингредиент")
        search.performTextInput("Negroni")
        ui.onNodeWithText("Негрони").assertDoesNotExist()
        ui.onNodeWithText("Белый негрони").assertExists()
        search.performTextReplacement("неттакогококтейля")
        ui.onNodeWithText("Ничего не найдено").assertExists()
        ui.onNodeWithText("Сбросить поиск").performClick()
        ui.onNodeWithText("Негрони").assertIsDisplayed()
    }

    @Test fun authorAndDirectory() {
        start()
        ui.onNodeWithContentDescription("Справочник ингредиентов").performClick()
        ui.onNodeWithText("Бармены").performClick()
        ui.onNodeWithContentDescription("Имя или город").performTextInput("гамбург")
        ui.onNodeWithText("Йорг Мейер").performClick()
        ui.onNodeWithText("Базиликовый удар").performClick()
        ui.onNodeWithText("Йорг Мейер, Гамбург").assertIsDisplayed().performClick()
        ui.onNodeWithText("Базиликовый удар").assertIsDisplayed()
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Йорг Мейер, Гамбург").assertExists()
    }

    @Test @Config(qualifiers = "ru-rRU-w320dp-h640dp-port-xhdpi")
    fun smallPhone() {
        start()
        picture("compact")
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        ui.onNodeWithText("Лондонский сухой джин").performClick()
        picture("compact-bar")
    }

    @Test @Config(qualifiers = "ru-rRU-w800dp-h1100dp-port-mdpi")
    fun tablet() {
        start()
        picture("tablet")
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        picture("tablet-bar")
    }

    @Test @Config(qualifiers = "ru-rRU-w390dp-h844dp-port-night-xhdpi")
    fun darkPhone() {
        start()
        picture("night")
        ui.onNodeWithText("Негрони").performClick()
        picture("night-recipe")
        ui.onNodeWithContentDescription("Назад").performClick()
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        ui.onNodeWithText("Лондонский сухой джин").performClick()
        picture("night-picker")
    }

    @Test @Config(qualifiers = "ru-rRU-w740dp-h360dp-land-mdpi")
    fun landscape() {
        start()
        picture("landscape")
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        picture("landscape-bar")
        ui.onNodeWithText("Лондонский сухой джин").assertIsDisplayed().performClick()
        ui.onNodeWithText("Показать ", substring = true).assertIsDisplayed().performClick()
        ui.runOnIdle { check(799 in model.library.bar) }
    }

    @Test fun recipeAndParty() {
        start()
        ui.onNodeWithText("Негрони").performClick()
        ui.onNodeWithText("Лондонский сухой джин").assertExists()
        picture("recipe")
        ui.onNodeWithContentDescription("В избранное, Негрони").performClick()
        ui.onNodeWithContentDescription("Увеличить число порций").performClick()
        ui.onAllNodesWithText("60\u00A0мл").assertCountEquals(3)
        ui.onNode(hasText("Приготовление") and hasClickAction()).performClick()
        if (live) {
            ui.waitUntil(20000) { model.instructions[55] !is Instructions.Loading }
            check((model.instructions[55] as Instructions.Ready).about.isNotBlank())
            picture("steps")
            ui.onNodeWithText("Готовить по шагам").performClick()
            ui.onNodeWithText("Дальше").performClick()
            ui.onNodeWithText("Шаг 2 из 4").assertExists()
            picture("cooking")
            ui.onNodeWithContentDescription("Закрыть шаги").performClick()
        }
        ui.onNodeWithText("Состав").performClick()
        ui.onNode(hasScrollToNodeAction() and !hasAnyAncestor(hasScrollToNodeAction()))
            .performScrollToNode(hasText("В список покупок"))
        ui.onNodeWithText("В список покупок").performClick()
        ui.onNodeWithText("Открыть покупки").performClick()
        ui.onAllNodesWithText("60\u00A0мл").assertCountEquals(3)
        ui.onNodeWithText("Красный биттер").performClick()
        picture("shopping")
        ui.onNodeWithText("Избранное").performClick()
        ui.onNodeWithText("Негрони").assertIsDisplayed()
        picture("favorites")
    }
}
