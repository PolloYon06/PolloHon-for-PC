package tachiyomi.core.common.storage

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.File

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class JvmFolderProvider(
    private val baseDir: File,
) : FolderProvider {

    @Inject
    constructor() : this(defaultStorageDir())

    override fun directory(): File = baseDir

    override fun path(): String = baseDir.absolutePath

    companion object {
        fun defaultStorageDir(
            env: Map<String, String> = System.getenv(),
            userHome: String = System.getProperty("user.home"),
        ): File {
            val xdgData = env["XDG_DATA_HOME"]?.takeIf { it.isNotBlank() }
            val dataRoot = if (xdgData != null) File(xdgData) else File(userHome, ".local/share")
            return File(dataRoot, "PolloHon-for-PC")
        }
    }
}
