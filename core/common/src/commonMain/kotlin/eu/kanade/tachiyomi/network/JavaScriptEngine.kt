package eu.kanade.tachiyomi.network

expect class JavaScriptEngine {
    suspend fun <T> evaluate(script: String): T
}
