package mihon.core.archive

import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

actual class ArchiveReader(file: File) : Closeable {
    private val zipFile = ZipFile(file)

    actual fun <T> useEntries(block: (Sequence<ArchiveEntry>) -> T): T {
        val sequence = zipFile.entries().asSequence().map { entry ->
            ArchiveEntry(name = entry.name, isFile = !entry.isDirectory)
        }
        return block(sequence)
    }

    actual fun getInputStream(entryName: String): InputStream? {
        val entry = zipFile.getEntry(entryName) ?: return null
        return zipFile.getInputStream(entry)
    }

    actual override fun close() {
        zipFile.close()
    }
}
