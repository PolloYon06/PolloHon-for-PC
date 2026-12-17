package eu.kanade.tachiyomi.network

import okhttp3.OkHttpClient

expect class NetworkHelper {
    val client: OkHttpClient

    @Suppress("DEPRECATION")
    @Deprecated("The regular client handles Cloudflare by default")
    val cloudflareClient: OkHttpClient

    fun defaultUserAgentProvider(): String
}
