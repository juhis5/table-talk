package app.tabletalk.android

/** libtabletalk, the app's one native library. */
internal object NativeLibrary {
    fun load() = System.loadLibrary("tabletalk")
}
