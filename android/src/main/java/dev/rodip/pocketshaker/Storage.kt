package dev.rodip.pocketshaker

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import okhttp3.Call
import okhttp3.Request
import okio.Path.Companion.toOkioPath
import java.io.IOException

class LibraryStore(context: Context) : LibraryStorage {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    override fun read(key: String): String? = prefs.getString(key, null)
    override fun readBought(): Set<String> = prefs.getStringSet("bought", null).orEmpty().toSet()

    override fun write(values: Map<String, String>, bought: Set<String>) {
        prefs.edit {
            values.forEach { (key, value) -> putString(key, value) }
            putStringSet("bought", bought)
        }
    }
}

internal fun requestPage(url: String, newCall: (Request) -> Call = ShakerApplication.client::newCall): String {
    val request = Request.Builder().url(url)
        .header("User-Agent", "PocketShaker/1.0 (Android)")
        .header("Accept", "text/html")
        .build()
    return newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        val source = response.body?.source() ?: throw IOException("Empty page")
        if (source.request(MAX_PAGE_BYTES + 1)) throw IOException("Page too large")
        source.readUtf8()
    }
}

class AndroidShakerModel(application: Application) : AndroidViewModel(application) {
    val model = ShakerModel(
        viewModelScope, LibraryStore(application),
        InshakerPages(application.filesDir.resolve("instructions").toOkioPath()) { requestPage(it) }
    )
}
