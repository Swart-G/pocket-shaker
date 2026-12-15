package dev.rodip.pocketshaker

/** Robolectric initializes manifest providers lazily, unlike the Android OS. */
class TestShakerApplication : ShakerApplication() {
    override fun onCreate() {
        super.onCreate()
        checkNotNull(contentResolver.acquireContentProviderClient("$packageName.resources.AndroidContextProvider")).close()
    }
}
