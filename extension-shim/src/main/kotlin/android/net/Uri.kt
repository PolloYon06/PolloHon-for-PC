@file:Suppress("PackageDirectoryMismatch", "unused")

package android.net

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

open class Uri private constructor(private val raw: String) {
    private val parsed: URI? = runCatching { URI.create(raw) }.getOrNull()

    val scheme: String? get() = parsed?.scheme
    val host: String? get() = parsed?.host
    val path: String? get() = parsed?.path
    val query: String? get() = parsed?.query
    val fragment: String? get() = parsed?.fragment
    val encodedPath: String? get() = parsed?.rawPath
    val lastPathSegment: String? get() = path?.trimEnd('/')?.substringAfterLast('/')?.ifEmpty { null }

    fun getQueryParameter(key: String): String? {
        val rawQuery = parsed?.rawQuery ?: return null
        for (pair in rawQuery.split('&')) {
            val idx = pair.indexOf('=')
            val k = if (idx >= 0) pair.substring(0, idx) else pair
            if (decode(k) == key) {
                return if (idx >= 0) decode(pair.substring(idx + 1)) else ""
            }
        }
        return null
    }

    fun buildUpon(): Builder = Builder(raw)

    override fun toString(): String = raw

    override fun equals(other: Any?): Boolean = other is Uri && raw == other.raw

    override fun hashCode(): Int = raw.hashCode()

    class Builder(initial: String? = null) {
        private var schemePart: String? = null
        private var authorityPart: String? = null
        private var pathPart: String = ""
        private val queryParams = mutableListOf<Pair<String, String>>()
        private var fragmentPart: String? = null

        init {
            if (initial != null) {
                runCatching { URI.create(initial) }.getOrNull()?.let { uri ->
                    schemePart = uri.scheme
                    authorityPart = uri.rawAuthority
                    pathPart = uri.rawPath ?: ""
                    fragmentPart = uri.rawFragment
                    uri.rawQuery?.split('&')?.filter { it.isNotEmpty() }?.forEach { pair ->
                        val idx = pair.indexOf('=')
                        if (idx >= 0) {
                            queryParams += decode(pair.substring(0, idx)) to decode(pair.substring(idx + 1))
                        } else {
                            queryParams += decode(pair) to ""
                        }
                    }
                }
            }
        }

        fun scheme(scheme: String?): Builder = apply { schemePart = scheme }
        fun authority(authority: String?): Builder = apply { authorityPart = authority }
        fun path(path: String?): Builder = apply { pathPart = path ?: "" }
        fun appendPath(newSegment: String): Builder = apply {
            val trimmed = newSegment.trimStart('/')
            pathPart = if (pathPart.endsWith("/")) "$pathPart$trimmed" else "$pathPart/$trimmed"
        }
        fun appendQueryParameter(key: String, value: String?): Builder = apply {
            if (value != null) queryParams += key to value
        }
        fun clearQuery(): Builder = apply { queryParams.clear() }
        fun fragment(fragment: String?): Builder = apply { fragmentPart = fragment }

        fun build(): Uri {
            val sb = StringBuilder()
            if (!schemePart.isNullOrEmpty()) sb.append(schemePart).append(':')
            if (!authorityPart.isNullOrEmpty()) sb.append("//").append(authorityPart)
            if (pathPart.isNotEmpty()) {
                if (!pathPart.startsWith('/') && authorityPart != null) sb.append('/')
                sb.append(pathPart)
            }
            if (queryParams.isNotEmpty()) {
                sb.append('?')
                sb.append(queryParams.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" })
            }
            if (!fragmentPart.isNullOrEmpty()) sb.append('#').append(fragmentPart)
            return Uri(sb.toString())
        }
    }

    companion object {
        @JvmStatic
        fun parse(uriString: String): Uri = Uri(uriString)

        @JvmStatic
        fun encode(s: String): String = URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20")

        @JvmStatic
        fun decode(s: String): String = URLDecoder.decode(s, StandardCharsets.UTF_8)
    }
}
