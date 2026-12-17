package mihon.core.archive

import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipWriter(file: File) : Closeable {
    private val zipOut = ZipOutputStream(BufferedOutputStream(FileOutputStream(file))).apply {
        setLevel(Deflater.NO_COMPRESSION)
    }

    fun write(file: File) {
        zipOut.putNextEntry(ZipEntry(file.name))
        file.inputStream().use { input ->
            input.copyTo(zipOut)
        }
        zipOut.closeEntry()
    }

    override fun close() {
        zipOut.close()
    }
}
