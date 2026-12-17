@file:Suppress("PackageDirectoryMismatch", "unused")

package android.os

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Suppress("ktlint:standard:class-naming")
object Build {
    const val MANUFACTURER: String = "Linux"
    const val MODEL: String = "Desktop"
    const val DEVICE: String = "PC"

    @JvmField
    val SUPPORTED_ABIS: Array<String> = arrayOf("x86_64", "arm64-v8a")

    object VERSION {
        const val SDK_INT: Int = 34
        const val RELEASE: String = "14"
    }

    object VERSION_CODES {
        const val M: Int = 23
        const val N: Int = 24
        const val O: Int = 26
        const val P: Int = 28
        const val Q: Int = 29
        const val R: Int = 30
        const val S: Int = 31
        const val TIRAMISU: Int = 33
        const val UPSIDE_DOWN_CAKE: Int = 34
    }
}

class Looper private constructor() {
    val thread: Thread = Thread.currentThread()

    companion object {
        private val MAIN = Looper()

        @JvmStatic
        fun getMainLooper(): Looper = MAIN

        @JvmStatic
        fun myLooper(): Looper = MAIN
    }
}

open class Handler(val looper: Looper = Looper.getMainLooper()) {
    fun post(r: Runnable): Boolean {
        EXECUTOR.execute(r)
        return true
    }

    fun postDelayed(r: Runnable, delayMillis: Long): Boolean {
        EXECUTOR.schedule(r, delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        return true
    }

    companion object {
        private val EXECUTOR = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "android-shim-handler").apply { isDaemon = true }
        }
    }
}
