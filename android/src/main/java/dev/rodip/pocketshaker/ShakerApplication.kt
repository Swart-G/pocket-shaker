package dev.rodip.pocketshaker

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Photos and HTML share DNS, TLS connections and retries when the network changes. */
class ShakerApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader() = ImageLoader.Builder(this)
        .okHttpClient { client }
        .build()

    companion object {
        val client by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .callTimeout(35, TimeUnit.SECONDS)
                .followSslRedirects(false)
                .build()
        }
    }
}
