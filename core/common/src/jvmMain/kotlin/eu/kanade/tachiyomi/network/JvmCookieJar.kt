package eu.kanade.tachiyomi.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

class JvmCookieJar : CookieJar {
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host
        val existing = cookieStore.computeIfAbsent(host) { mutableListOf() }
        synchronized(existing) {
            for (cookie in cookies) {
                existing.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
                if (cookie.expiresAt > System.currentTimeMillis()) {
                    existing.add(cookie)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val result = mutableListOf<Cookie>()
        for ((_, cookies) in cookieStore) {
            synchronized(cookies) {
                cookies.removeAll { it.expiresAt <= now }
                for (cookie in cookies) {
                    if (cookie.matches(url)) {
                        result.add(cookie)
                    }
                }
            }
        }
        return result
    }

    fun get(url: HttpUrl): List<Cookie> = loadForRequest(url)

    fun remove(url: HttpUrl, cookieNames: List<String>? = null, maxAge: Int = -1): Int {
        var removed = 0
        val cookies = cookieStore[url.host] ?: return 0
        synchronized(cookies) {
            val iterator = cookies.iterator()
            while (iterator.hasNext()) {
                val cookie = iterator.next()
                if (cookieNames == null || cookie.name in cookieNames) {
                    iterator.remove()
                    removed++
                }
            }
        }
        return removed
    }

    fun removeAll() {
        cookieStore.clear()
    }
}
