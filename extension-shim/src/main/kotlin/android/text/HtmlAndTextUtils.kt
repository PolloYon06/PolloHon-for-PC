@file:Suppress("PackageDirectoryMismatch", "unused")

package android.text

import org.jsoup.Jsoup
import org.jsoup.nodes.Entities

interface Spanned : CharSequence

private class SimpleSpanned(private val text: String) : Spanned, CharSequence by text {
    override fun toString(): String = text
}

object Html {
    const val FROM_HTML_MODE_LEGACY: Int = 0
    const val FROM_HTML_MODE_COMPACT: Int = 63

    @JvmStatic
    fun fromHtml(source: String?): Spanned = fromHtml(source, FROM_HTML_MODE_LEGACY)

    @JvmStatic
    fun fromHtml(source: String?, flags: Int): Spanned {
        if (source.isNullOrEmpty()) return SimpleSpanned("")
        return SimpleSpanned(Jsoup.parse(source).wholeText().trim())
    }

    @JvmStatic
    fun escapeHtml(text: CharSequence?): String {
        if (text == null) return ""
        return Entities.escape(text.toString())
    }
}

object TextUtils {
    @JvmStatic
    fun isEmpty(str: CharSequence?): Boolean = str == null || str.isEmpty()

    @JvmStatic
    fun join(delimiter: CharSequence, tokens: Iterable<*>): String = tokens.joinToString(delimiter)

    @JvmStatic
    fun join(delimiter: CharSequence, tokens: Array<*>): String = tokens.joinToString(delimiter)

    @JvmStatic
    fun htmlEncode(s: String): String = Entities.escape(s)
}
