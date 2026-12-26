package me.zhanghai.android.files.analyzer

import android.os.Environment
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructStat
import androidx.annotation.WorkerThread
import androidx.lifecycle.ViewModel
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import me.zhanghai.android.files.R
import me.zhanghai.android.files.app.application
import me.zhanghai.android.files.compat.getDescriptionCompat
import me.zhanghai.android.files.compat.isPrimaryCompat
import me.zhanghai.android.files.compat.pathCompat
import me.zhanghai.android.files.storage.StorageVolumeListLiveData
import me.zhanghai.android.files.util.StatefulLoader
import me.zhanghai.android.files.util.isMounted
import me.zhanghai.android.files.util.supportsExternalStorageManager
import me.zhanghai.android.files.util.valueCompat

class StorageUsage(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val size: Long
)

class StorageAnalyzerViewModel : ViewModel() {
    val loader = StatefulLoader<List<StorageUsage>>()

    private class Location(val path: String, val title: String)

    // No location means the list of storage volumes.
    private val locations = mutableListOf<Location>()

    // Sizes of all directories that were visited, so that going into them is instant.
    private val directorySizes = ConcurrentHashMap<String, Long>()

    private val volumes = StorageVolumeListLiveData.valueCompat
        .filter {
            it.isMounted &&
                (it.isPrimaryCompat || Environment::class.supportsExternalStorageManager())
        }
        .map {
            Location(
                it.pathCompat, if (it.isPrimaryCompat) {
                    application.getString(R.string.storage_primary_volume_title)
                } else {
                    it.getDescriptionCompat(application)
                }
            )
        }

    val currentPath: String?
        get() = locations.lastOrNull()?.path

    val currentTitle: String?
        get() = locations.lastOrNull()?.title

    val canNavigateUp: Boolean
        get() = locations.size > if (volumes.size == 1) 1 else 0

    init {
        volumes.singleOrNull()?.let { locations += it }
        load()
    }

    fun navigateTo(usage: StorageUsage) {
        locations += Location(usage.path, usage.name)
        load()
    }

    fun navigateUp() {
        locations.removeAt(locations.size - 1)
        load()
    }

    fun refresh() {
        directorySizes.clear()
        load()
    }

    private fun load() {
        val path = currentPath
        loader.load(clear = true) {
            val usages = if (path != null) {
                getUsages(path)
            } else {
                volumes.map { StorageUsage(it.path, it.title, true, getDirectorySize(it.path)) }
            }
            usages.sortedByDescending { it.size }
        }
    }

    @WorkerThread
    private fun getUsages(directory: String): List<StorageUsage> =
        (File(directory).list() ?: emptyArray()).mapNotNull { name ->
            val path = "$directory/$name"
            val stat = lstat(path) ?: return@mapNotNull null
            val isDirectory = OsConstants.S_ISDIR(stat.st_mode)
            val size = if (isDirectory) getDirectorySize(path) else stat.st_size
            StorageUsage(path, name, isDirectory, size)
        }

    @WorkerThread
    private fun getDirectorySize(directory: String): Long {
        directorySizes[directory]?.let { return it }
        var size = 0L
        for (name in File(directory).list() ?: emptyArray()) {
            if (Thread.currentThread().isInterrupted) {
                // The size is incomplete, so don't remember it.
                return size
            }
            val path = "$directory/$name"
            val stat = lstat(path) ?: continue
            size += if (OsConstants.S_ISDIR(stat.st_mode)) getDirectorySize(path) else stat.st_size
        }
        if (!Thread.currentThread().isInterrupted) {
            directorySizes[directory] = size
        }
        return size
    }

    // Symbolic links are not followed, so nothing is counted twice.
    private fun lstat(path: String): StructStat? =
        try {
            Os.lstat(path)
        } catch (e: ErrnoException) {
            null
        }

    override fun onCleared() {
        loader.cancel()
    }
}
