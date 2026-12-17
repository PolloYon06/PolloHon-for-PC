@file:Suppress("PackageDirectoryMismatch", "unused")

package android.util

import java.io.PrintWriter
import java.io.StringWriter

object Log {
    const val VERBOSE: Int = 2
    const val DEBUG: Int = 3
    const val INFO: Int = 4
    const val WARN: Int = 5
    const val ERROR: Int = 6
    const val ASSERT: Int = 7

    @JvmStatic
    fun v(tag: String?, msg: String): Int = println(VERBOSE, tag, msg)

    @JvmStatic
    fun v(tag: String?, msg: String?, tr: Throwable?): Int = println(VERBOSE, tag, "$msg\n${getStackTraceString(tr)}")

    @JvmStatic
    fun d(tag: String?, msg: String): Int = println(DEBUG, tag, msg)

    @JvmStatic
    fun d(tag: String?, msg: String?, tr: Throwable?): Int = println(DEBUG, tag, "$msg\n${getStackTraceString(tr)}")

    @JvmStatic
    fun i(tag: String?, msg: String): Int = println(INFO, tag, msg)

    @JvmStatic
    fun i(tag: String?, msg: String?, tr: Throwable?): Int = println(INFO, tag, "$msg\n${getStackTraceString(tr)}")

    @JvmStatic
    fun w(tag: String?, msg: String): Int = println(WARN, tag, msg)

    @JvmStatic
    fun w(tag: String?, tr: Throwable?): Int = println(WARN, tag, getStackTraceString(tr))

    @JvmStatic
    fun w(tag: String?, msg: String?, tr: Throwable?): Int = println(WARN, tag, "$msg\n${getStackTraceString(tr)}")

    @JvmStatic
    fun e(tag: String?, msg: String): Int = println(ERROR, tag, msg)

    @JvmStatic
    fun e(tag: String?, msg: String?, tr: Throwable?): Int = println(ERROR, tag, "$msg\n${getStackTraceString(tr)}")

    @JvmStatic
    fun getStackTraceString(tr: Throwable?): String {
        if (tr == null) return ""
        val sw = StringWriter()
        PrintWriter(sw).use { tr.printStackTrace(it) }
        return sw.toString()
    }

    @JvmStatic
    fun println(priority: Int, tag: String?, msg: String): Int {
        if (priority >= WARN) {
            System.err.println("[Ext/$tag] $msg")
        }
        return msg.length
    }
}
