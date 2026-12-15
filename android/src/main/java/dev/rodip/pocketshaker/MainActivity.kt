package dev.rodip.pocketshaker

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity(), DeviceActions {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = SystemBarStyle.auto(TRANSPARENT, android.graphics.Color.DKGRAY))
        setContent {
            val model = viewModel<AndroidShakerModel>().model
            ReportDrawnWhen { model.catalog != null || model.loadError }
            ShakerTheme { PocketShaker(model, this@MainActivity) }
        }
    }

    override fun openSource(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Установите браузер, чтобы открыть Inshaker", Toast.LENGTH_LONG).show()
        }
    }

    override fun share(message: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(intent, "Поделиться"))
    }

    override var keepScreenOn: Boolean
        get() = window.decorView.keepScreenOn
        set(value) { window.decorView.keepScreenOn = value }
}
