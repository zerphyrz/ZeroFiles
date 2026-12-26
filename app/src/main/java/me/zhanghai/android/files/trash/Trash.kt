package me.zhanghai.android.files.trash

import android.os.Environment
import androidx.annotation.WorkerThread
import java8.nio.file.FileVisitResult
import java8.nio.file.Files
import java8.nio.file.Path
import java8.nio.file.Paths
import java8.nio.file.SimpleFileVisitor
import java8.nio.file.StandardCopyOption
import java8.nio.file.attribute.BasicFileAttributes
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import me.zhanghai.android.files.compat.isPrimaryCompat
import me.zhanghai.android.files.compat.pathCompat
import me.zhanghai.android.files.provider.common.createDirectories
import me.zhanghai.android.files.provider.common.delete
import me.zhanghai.android.files.provider.common.exists
import me.zhanghai.android.files.provider.common.moveTo
import me.zhanghai.android.files.provider.linux.isLinuxPath
import me.zhanghai.android.files.storage.StorageVolumeListLiveData
import me.zhanghai.android.files.util.isMounted
import me.zhanghai.android.files.util.supportsExternalStorageManager
import me.zhanghai.android.files.util.valueCompat

/**
 * A trash bin on each writable storage volume.
 *
 * Every trashed file has its own entry directory, laid out as
 * `<volume>/.ZeroFiles/Trash/<id>/{info,data/<original name>}`. Files are only ever renamed within
 * their volume, so that nothing can be lost halfway.
 */
object Trash {
    private const val APP_DIRECTORY = ".ZeroFiles"
    private const val TRASH_DIRECTORY = "$APP_DIRECTORY/Trash"
    private const val INFO_FILE = "info"
    private const val DATA_DIRECTORY = "data"
    private const val INFO_VERSION = 1

    private val volumePaths: List<String>
        get() =
            StorageVolumeListLiveData.valueCompat
                .filter {
                    it.isMounted &&
                        (it.isPrimaryCompat || Environment::class.supportsExternalStorageManager())
                }
                .map { it.pathCompat }

    fun isInTrash(path: String): Boolean = path.contains("/$APP_DIRECTORY/")

    private fun getVolumePath(path: Path): String? {
        if (!path.isLinuxPath) {
            return null
        }
        val pathString = path.toString()
        return volumePaths.find { pathString.startsWith("$it/") }
    }

    /** Whether the path can go to trash, which requires being on a writable storage volume. */
    fun canTrash(path: Path): Boolean {
        val volumePath = getVolumePath(path) ?: return false
        val appPath = "$volumePath/$APP_DIRECTORY"
        val pathString = path.toString()
        return pathString != appPath && !pathString.startsWith("$appPath/")
    }

    @WorkerThread
    @Throws(IOException::class)
    fun moveToTrash(path: Path) {
        if (!canTrash(path)) {
            throw IOException("Cannot move to trash: $path")
        }
        val volumePath = getVolumePath(path)!!
        val now = System.currentTimeMillis()
        val entryDirectory = File(volumePath, "$TRASH_DIRECTORY/${UUID.randomUUID()}")
        val dataDirectory = File(entryDirectory, DATA_DIRECTORY)
        if (!dataDirectory.mkdirs()) {
            throw IOException("Cannot create $dataDirectory")
        }
        try {
            File(volumePath, "$APP_DIRECTORY/.nomedia").createNewFile()
            DataOutputStream(File(entryDirectory, INFO_FILE).outputStream()).use {
                it.writeInt(INFO_VERSION)
                it.writeLong(now)
                it.writeUTF(path.parent.toString())
            }
            path.moveTo(
                (Paths.get(dataDirectory.path) as Path).resolve(path.fileName),
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (e: IOException) {
            // These only succeed when the entry is empty, so they can never delete user data.
            if (dataDirectory.delete()) {
                File(entryDirectory, INFO_FILE).delete()
                entryDirectory.delete()
            }
            throw e
        }
    }

    @WorkerThread
    @Throws(IOException::class)
    fun restore(entry: TrashEntry) {
        val directory: Path = Paths.get(entry.originalDirectory)
        directory.createDirectories()
        var target = directory.resolve(entry.path.fileName)
        val name = entry.name
        val extensionIndex = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        var count = 1
        while (target.exists()) {
            target = directory.resolve(
                "${name.substring(0, extensionIndex)} ($count)${name.substring(extensionIndex)}"
            )
            ++count
        }
        entry.path.moveTo(target, StandardCopyOption.ATOMIC_MOVE)
        val entryDirectory = File(entry.entryDirectory)
        if (File(entryDirectory, DATA_DIRECTORY).delete()) {
            File(entryDirectory, INFO_FILE).delete()
            entryDirectory.delete()
        }
    }

    @WorkerThread
    fun getEntries(): List<TrashEntry> =
        volumePaths
            .flatMap { File(it, TRASH_DIRECTORY).listFiles()?.asList() ?: emptyList() }
            .mapNotNull { loadEntry(it) }
            .sortedByDescending { it.trashedAtMillis }

    private fun loadEntry(entryDirectory: File): TrashEntry? {
        val file = File(entryDirectory, DATA_DIRECTORY).listFiles()?.firstOrNull() ?: return null
        val volumePath = entryDirectory.parentFile!!.parentFile!!.parent!!
        return try {
            DataInputStream(File(entryDirectory, INFO_FILE).inputStream()).use {
                it.readInt()
                val trashedAtMillis = it.readLong()
                TrashEntry(entryDirectory.path, file.path, it.readUTF(), trashedAtMillis)
            }
        } catch (e: IOException) {
            // Still let the user get their file back.
            e.printStackTrace()
            TrashEntry(entryDirectory.path, file.path, volumePath, entryDirectory.lastModified())
        }
    }

    @WorkerThread
    fun deleteExpired(days: Int) {
        val minTrashedAtMillis = System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L
        for (entry in getEntries()) {
            if (entry.trashedAtMillis >= minTrashedAtMillis) {
                continue
            }
            try {
                deleteRecursively(Paths.get(entry.entryDirectory))
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }

    // Unlike File.deleteRecursively(), this doesn't follow symbolic links.
    @Throws(IOException::class)
    private fun deleteRecursively(path: Path) {
        Files.walkFileTree(path, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
                file.delete()
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(
                directory: Path,
                exception: IOException?
            ): FileVisitResult {
                exception?.let { throw it }
                directory.delete()
                return FileVisitResult.CONTINUE
            }
        })
    }
}
