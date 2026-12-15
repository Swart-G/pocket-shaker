package dev.rodip.pocketshaker

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.compose.ui.window.ComposeUIViewController
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.prepareGet
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.io.readByteArray
import okio.IOException
import okio.Path.Companion.toPath
import platform.CoreGraphics.CGRectGetMidX
import platform.CoreGraphics.CGRectGetMidY
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

internal class AppleLibraryStore(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults
) : LibraryStorage {
    override fun read(key: String) = defaults.stringForKey(key)
    override fun readBought() = defaults.stringArrayForKey("bought").orEmpty().filterIsInstance<String>().toSet()

    override fun write(values: Map<String, String>, bought: Set<String>) {
        values.forEach { (key, value) -> defaults.setObject(value, forKey = key) }
        defaults.setObject(bought.toList(), forKey = "bought")
    }
}

private class AppleActions(private val controller: UIViewController) : DeviceActions {
    override fun openSource(url: String) {
        NSURL.URLWithString(url)?.let {
            UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any>(), completionHandler = null)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun share(message: String) {
        val sheet = UIActivityViewController(activityItems = listOf(message), applicationActivities = null)
        // iPad requires a popover anchor, including when the window is in Split View.
        sheet.popoverPresentationController?.apply {
            sourceView = controller.view
            val bounds = controller.view.bounds
            sourceRect = CGRectMake(CGRectGetMidX(bounds), CGRectGetMidY(bounds), 1.0, 1.0)
        }
        controller.presentViewController(sheet, animated = true, completion = null)
    }

    override var keepScreenOn: Boolean
        get() = UIApplication.sharedApplication.idleTimerDisabled
        set(value) { UIApplication.sharedApplication.idleTimerDisabled = value }
}

// Coil manages image caching. Only extracted steps and descriptions go to Application Support.
private val client by lazy {
    HttpClient(Darwin) {
        engine { configureSession { URLCache = null } }
        install(HttpTimeout) {
            requestTimeoutMillis = 35_000
            connectTimeoutMillis = 12_000
            socketTimeoutMillis = 20_000
        }
    }
}

private suspend fun requestPage(url: String): String = client.prepareGet(url) {
    header("User-Agent", "PocketShaker/1.0 (iOS)")
    accept(ContentType.Text.Html)
}.execute { response ->
    if (!response.status.isSuccess()) throw IOException("HTTP ${response.status}")
    val bytes = response.bodyAsChannel().readRemaining(MAX_PAGE_BYTES + 1).readByteArray()
    if (bytes.size > MAX_PAGE_BYTES) throw IOException("Page too large")
    bytes.decodeToString()
}

// XCUITest must not overwrite the user's bar when the same simulator is reused.
private fun libraryStore(): AppleLibraryStore {
    val arguments = NSProcessInfo.processInfo.arguments
    if ("-UITesting" !in arguments) return AppleLibraryStore()
    val suite = "dev.rodip.pocketshaker.uitests.library"
    val defaults = NSUserDefaults(suiteName = suite)
    if ("-ResetTestLibrary" in arguments) defaults.removePersistentDomainForName(suite)
    return AppleLibraryStore(defaults)
}

fun MainViewController(): UIViewController = ComposeUIViewController {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(client)) }
            .build()
    }
    val controller = LocalUIViewController.current
    val actions = remember(controller) { AppleActions(controller) }
    val scope = rememberCoroutineScope()
    val model = remember(scope) {
        val directory = NSHomeDirectory().toPath() / "Library" / "Application Support" / "instructions"
        ShakerModel(scope, libraryStore(), InshakerPages(directory, ::requestPage))
    }
    ShakerTheme { PocketShaker(model, actions) }
}
