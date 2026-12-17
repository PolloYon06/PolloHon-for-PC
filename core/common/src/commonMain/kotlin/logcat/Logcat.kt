package logcat

import java.io.PrintWriter
import java.io.StringWriter

enum class LogPriority(val priorityInt: Int) {
    VERBOSE(2),
    DEBUG(3),
    INFO(4),
    WARN(5),
    ERROR(6),
    ASSERT(7),
}

interface LogcatLogger {
    fun isLoggable(priority: LogPriority): Boolean = true

    fun log(
        priority: LogPriority,
        tag: String,
        message: String,
    )

    companion object {
        val loggers: MutableList<LogcatLogger> = mutableListOf()

        @Volatile
        var isInstalled: Boolean = false
            private set

        fun install(logger: LogcatLogger? = null) {
            isInstalled = true
            if (logger != null) {
                loggers += logger
            }
        }
    }
}

fun Throwable.asLog(): String {
    val sw = StringWriter(256)
    PrintWriter(sw, false).use { pw ->
        printStackTrace(pw)
        pw.flush()
    }
    return sw.toString()
}

inline fun Any.logcat(
    priority: LogPriority = LogPriority.DEBUG,
    tag: String? = null,
    message: () -> String,
) {
    val resolvedTag = tag ?: javaClass.simpleName.ifEmpty { "PolloHon" }
    val loggers = LogcatLogger.loggers
    if (loggers.isEmpty()) {
        if (priority.priorityInt >= LogPriority.WARN.priorityInt) {
            System.err.println("[$priority/$resolvedTag] ${message()}")
        }
        return
    }
    var text: String? = null
    for (logger in loggers) {
        if (logger.isLoggable(priority)) {
            val resolved = text ?: message().also { text = it }
            logger.log(priority, resolvedTag, resolved)
        }
    }
}
