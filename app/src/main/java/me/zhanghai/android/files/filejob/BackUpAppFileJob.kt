package me.zhanghai.android.files.filejob

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import me.zhanghai.android.files.R
import me.zhanghai.android.files.util.showToast

/**
 * Copies the APK of an installed app, or puts all of them into a single archive if there are many,
 * because an app that was installed as split APKs only works with all of them.
 *
 * Installed APKs are readable by everyone, so this uses [File] instead of our file system, which
 * would ask for root access outside of shared storage.
 */
class BackUpAppFileJob(private val apks: List<File>, private val target: File) : FileJob() {
    @Throws(IOException::class)
    override fun run() {
        val directory = target.parentFile!!
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("Cannot create $directory")
        }
        // Never leave an incomplete backup that looks like a good one.
        val temporaryFile = File(directory, "${target.name}.part")
        try {
            temporaryFile.outputStream().use { outputStream ->
                val apk = apks.singleOrNull()
                if (apk != null) {
                    apk.inputStream().use { it.copyToInterruptibly(outputStream) }
                } else {
                    writeArchive(outputStream)
                }
            }
            if (!temporaryFile.renameTo(target)) {
                throw IOException("Cannot create $target")
            }
        } finally {
            temporaryFile.delete()
        }
        service.showToast(service.getString(R.string.apps_back_up_success_format, target.path))
    }

    private fun writeArchive(outputStream: OutputStream) {
        ZipOutputStream(outputStream.buffered()).use { zipOutputStream ->
            // APKs are already compressed.
            zipOutputStream.setLevel(Deflater.NO_COMPRESSION)
            for (apk in apks) {
                zipOutputStream.putNextEntry(ZipEntry(apk.name))
                apk.inputStream().use { it.copyToInterruptibly(zipOutputStream) }
                zipOutputStream.closeEntry()
            }
        }
    }

    private fun InputStream.copyToInterruptibly(outputStream: OutputStream) {
        val buffer = ByteArray(256 * 1024)
        while (true) {
            if (Thread.interrupted()) {
                throw InterruptedIOException()
            }
            val size = read(buffer)
            if (size == -1) {
                break
            }
            outputStream.write(buffer, 0, size)
        }
    }
}
