package tachiyomi.data.release

actual fun primaryAbi(): String? = System.getProperty("os.arch")
