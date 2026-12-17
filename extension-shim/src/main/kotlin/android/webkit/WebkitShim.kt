@file:Suppress("PackageDirectoryMismatch", "unused")

package android.webkit

import android.content.Context
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap

abstract class CookieManager {
    abstract fun setAcceptCookie(accept: Boolean)
    abstract fun getCookie(url: String?): String?
    abstract fun setCookie(url: String?, value: String?)
    abstract fun removeAllCookies(callback: ValueCallback<Boolean>?)
    abstract fun flush()

    companion object {
        @Volatile
        var bridge: CookieManager = InMemoryShimCookieManager()

        @JvmStatic
        fun getInstance(): CookieManager = bridge
    }
}

fun interface ValueCallback<T> {
    fun onReceiveValue(value: T)
}

class InMemoryShimCookieManager : CookieManager() {
    private val map = ConcurrentHashMap<String, MutableMap<String, String>>()

    override fun setAcceptCookie(accept: Boolean) = Unit

    override fun getCookie(url: String?): String? {
        val host = url?.toHttpUrlOrNull()?.host ?: return null
        val cookies = map[host] ?: return null
        if (cookies.isEmpty()) return null
        return cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    override fun setCookie(url: String?, value: String?) {
        val httpUrl = url?.toHttpUrlOrNull() ?: return
        val raw = value ?: return
        val parsed = Cookie.parse(httpUrl, raw)
        if (parsed != null) {
            map.computeIfAbsent(httpUrl.host) { ConcurrentHashMap() }[parsed.name] = parsed.value
        }
    }

    override fun removeAllCookies(callback: ValueCallback<Boolean>?) {
        map.clear()
        callback?.onReceiveValue(true)
    }

    override fun flush() = Unit
}

object WebSettings {
    @JvmStatic
    fun getDefaultUserAgent(context: Context?): String =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
}
