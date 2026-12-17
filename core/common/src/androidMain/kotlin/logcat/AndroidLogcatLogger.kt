package logcat

import android.util.Log

class AndroidLogcatLogger(
    private val minPriority: LogPriority = LogPriority.DEBUG,
) : LogcatLogger {

    override fun isLoggable(priority: LogPriority): Boolean {
        return priority.priorityInt >= minPriority.priorityInt
    }

    override fun log(
        priority: LogPriority,
        tag: String,
        message: String,
    ) {
        Log.println(priority.priorityInt, tag, message)
    }
}
