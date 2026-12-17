@file:Suppress("PackageDirectoryMismatch", "unused")

package android.app

import android.content.Context
import java.io.File

open class Application(
    dataDir: File? = null,
) : Context(dataDir ?: Context().getFilesDir().parentFile) {
    override fun getApplicationContext(): Context = this
}
