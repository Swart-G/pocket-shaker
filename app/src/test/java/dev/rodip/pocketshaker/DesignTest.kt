package dev.rodip.pocketshaker

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.core.view.drawToBitmap
import androidx.compose.ui.unit.dp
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
class DesignTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun print() {
        var opened = false
        ui.setContent {
            ShakerTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Pocket Shaker", style = heading())
                        SearchField("", "Коктейль или ингредиент", Modifier.fillMaxWidth()) {}
                        HomeBarPrint(emptySet(), 0) { opened = true }
                        HomeBarPrint(setOf(799), 12) {}
                        Row { Symbol.entries.take(7).forEach { Glyph(it, Modifier.padding(7.dp)) } }
                    }
                }
            }
        }
        val picture = ui.runOnIdle { ui.activity.window.decorView.drawToBitmap() }
        File("build/screenshots").mkdirs()
        File("build/screenshots/print.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        ui.onNodeWithText("Выбрать алкоголь").performClick()
        ui.runOnIdle { check(opened) }
    }
}
