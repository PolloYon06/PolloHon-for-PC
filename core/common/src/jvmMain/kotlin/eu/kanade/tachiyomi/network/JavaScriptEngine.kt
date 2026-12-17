package eu.kanade.tachiyomi.network

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mozilla.javascript.Context
import org.mozilla.javascript.Undefined

@Suppress("UNCHECKED_CAST")
@SingleIn(AppScope::class)
actual class JavaScriptEngine @Inject constructor() {

    actual suspend fun <T> evaluate(script: String): T = withContext(Dispatchers.Default) {
        val cx = Context.enter()
        try {
            cx.optimizationLevel = -1
            cx.languageVersion = Context.VERSION_ES6
            val scope = cx.initStandardObjects()
            val raw = cx.evaluateString(scope, script, "extension.js", 1, null)
            val unwrapped = when {
                raw == null || raw is Undefined -> null
                raw is Number -> {
                    val d = raw.toDouble()
                    if (d % 1.0 == 0.0 && d in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) {
                        d.toInt()
                    } else {
                        d
                    }
                }
                raw is Boolean || raw is String -> raw
                else -> Context.toString(raw)
            }
            unwrapped as T
        } finally {
            Context.exit()
        }
    }
}
