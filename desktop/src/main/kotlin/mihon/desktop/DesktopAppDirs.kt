package mihon.desktop

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Resolves XDG Base Directory paths on Linux (compatible across Arch Linux and other distros).
 */
data class DesktopAppDirs(
    val dataDir: Path,
    val configDir: Path,
    val cacheDir: Path,
) {
    fun ensureCreated() {
        Files.createDirectories(dataDir)
        Files.createDirectories(configDir)
        Files.createDirectories(cacheDir)
    }

    companion object {
        private const val APP_DIR_NAME = "PolloHon-for-PC"

        fun resolve(
            env: Map<String, String> = System.getenv(),
            userHome: String = System.getProperty("user.home"),
        ): DesktopAppDirs {
            fun xdgOrDefault(envKey: String, fallbackRelative: String): Path {
                val value = env[envKey]?.takeIf { it.isNotBlank() }
                val base = if (value != null) Paths.get(value) else Paths.get(userHome, fallbackRelative)
                return base.resolve(APP_DIR_NAME)
            }

            return DesktopAppDirs(
                dataDir = xdgOrDefault("XDG_DATA_HOME", ".local/share"),
                configDir = xdgOrDefault("XDG_CONFIG_HOME", ".config"),
                cacheDir = xdgOrDefault("XDG_CACHE_HOME", ".cache"),
            )
        }
    }
}
