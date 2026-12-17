@file:Suppress("PackageDirectoryMismatch", "unused")

package android.util

import java.nio.charset.StandardCharsets
import java.util.Base64 as JavaBase64

object Base64 {
    const val DEFAULT: Int = 0
    const val NO_PADDING: Int = 1
    const val NO_WRAP: Int = 2
    const val CRLF: Int = 4
    const val URL_SAFE: Int = 8
    const val NO_CLOSE: Int = 16

    @JvmStatic
    fun decode(str: String, flags: Int): ByteArray {
        val cleaned = str.trim().replace("\r", "").replace("\n", "")
        val decoder = if ((flags and URL_SAFE) != 0 || '-' in cleaned || '_' in cleaned) {
            JavaBase64.getUrlDecoder()
        } else {
            JavaBase64.getDecoder()
        }
        return decoder.decode(cleaned)
    }

    @JvmStatic
    fun decode(input: ByteArray, flags: Int): ByteArray =
        decode(String(input, StandardCharsets.ISO_8859_1), flags)

    @JvmStatic
    fun decode(input: ByteArray, offset: Int, len: Int, flags: Int): ByteArray =
        decode(String(input, offset, len, StandardCharsets.ISO_8859_1), flags)

    @JvmStatic
    fun encode(input: ByteArray, flags: Int): ByteArray =
        encodeToString(input, flags).toByteArray(StandardCharsets.ISO_8859_1)

    @JvmStatic
    fun encode(input: ByteArray, offset: Int, len: Int, flags: Int): ByteArray =
        encode(input.copyOfRange(offset, offset + len), flags)

    @JvmStatic
    fun encodeToString(input: ByteArray, flags: Int): String {
        var encoder = if ((flags and URL_SAFE) != 0) {
            JavaBase64.getUrlEncoder()
        } else if ((flags and NO_WRAP) != 0) {
            JavaBase64.getEncoder()
        } else {
            val sep = if ((flags and CRLF) !=
                0
            ) {
                byteArrayOf('\r'.code.toByte(), '\n'.code.toByte())
            } else {
                byteArrayOf('\n'.code.toByte())
            }
            JavaBase64.getMimeEncoder(76, sep)
        }
        if ((flags and NO_PADDING) != 0) {
            encoder = encoder.withoutPadding()
        }
        val encoded = encoder.encodeToString(input)
        return if ((flags and NO_WRAP) != 0) encoded else "$encoded\n"
    }

    @JvmStatic
    fun encodeToString(input: ByteArray, offset: Int, len: Int, flags: Int): String =
        encodeToString(input.copyOfRange(offset, offset + len), flags)
}
