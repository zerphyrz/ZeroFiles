package me.zhanghai.android.files.filelist

import android.database.ContentObserver
import android.os.AsyncTask
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import java8.nio.file.Path
import java8.nio.file.Paths
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import me.zhanghai.android.files.app.contentResolver
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.loadFileItem
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.trash.Trash
import me.zhanghai.android.files.util.CloseableLiveData
import me.zhanghai.android.files.util.DebouncedRunnable
import me.zhanghai.android.files.util.Failure
import me.zhanghai.android.files.util.Loading
import me.zhanghai.android.files.util.Stateful
import me.zhanghai.android.files.util.Success
import me.zhanghai.android.files.util.valueCompat

class CollectionFileListLiveData(
    private val collection: FileCollection,
    private val query: String?
) : CloseableLiveData<Stateful<List<FileItem>>>() {
    private var future: Future<Unit>? = null

    private val handler = Handler(Looper.getMainLooper())
    private val reloadRunnable = DebouncedRunnable(handler, 1000) { onChangeObserved() }
    private val contentObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            reloadRunnable()
        }
    }

    private var isChangedWhileInactive = false

    init {
        loadValue()
        if (collection != FileCollection.HIDDEN) {
            contentResolver.registerContentObserver(FILES_URI, true, contentObserver)
        }
    }

    fun loadValue() {
        future?.cancel(true)
        value = Loading(value?.value)
        val hiddenPaths = Settings.HIDDEN_PATHS.valueCompat
        val showHiddenFiles = Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat
        future = (AsyncTask.THREAD_POOL_EXECUTOR as ExecutorService).submit<Unit> {
            val value = try {
                val paths = if (collection == FileCollection.HIDDEN) {
                    hiddenPaths
                } else {
                    queryPaths(showHiddenFiles)
                }
                Success(loadFiles(paths))
            } catch (e: Exception) {
                Failure(valueCompat.value, e)
            }
            if (!Thread.currentThread().isInterrupted) {
                postValue(value)
            }
        }
    }

    private fun loadFiles(paths: List<String>): List<FileItem> {
        val files = mutableListOf<FileItem>()
        for (path in paths) {
            if (Thread.interrupted()) {
                Thread.currentThread().interrupt()
                break
            }
            val file = try {
                (Paths.get(path) as Path).loadFileItem()
            } catch (e: IOException) {
                // The file is gone but the media store hasn't noticed yet.
                continue
            }
            if (query != null && !file.name.contains(query, true)) {
                continue
            }
            if (collection != FileCollection.HIDDEN && file.attributes.isDirectory) {
                continue
            }
            files += file
            if (collection == FileCollection.RECENT && files.size >= RECENT_COUNT_MAX) {
                break
            }
        }
        if (collection == FileCollection.RECENT) {
            // The media store may have outdated times.
            files.sortByDescending { it.attributes.lastModifiedTime().toMillis() }
        }
        return files
    }

    @Suppress("DEPRECATION")
    private fun queryPaths(showHiddenFiles: Boolean): List<String> {
        val mediaType = MediaStore.Files.FileColumns.MEDIA_TYPE
        val selection: String
        val selectionArgs: Array<String>
        when (collection) {
            FileCollection.PHOTOS -> {
                selection = "$mediaType = ?"
                selectionArgs = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
            }
            FileCollection.MUSIC -> {
                selection = "$mediaType = ?"
                selectionArgs = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO.toString())
            }
            FileCollection.VIDEOS -> {
                selection = "$mediaType = ?"
                selectionArgs = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
            }
            FileCollection.DOCUMENTS -> {
                selection = DOCUMENT_EXTENSIONS.joinToString(" OR ") {
                    "${MediaStore.Files.FileColumns.DATA} LIKE ?"
                }
                selectionArgs = DOCUMENT_EXTENSIONS.map { "%.$it" }.toTypedArray()
            }
            else -> {
                selection = "${MediaStore.Files.FileColumns.DATE_MODIFIED} > ?"
                selectionArgs = arrayOf(
                    (System.currentTimeMillis() / 1000 - RECENT_SECONDS_MAX).toString()
                )
            }
        }
        val paths = mutableListOf<String>()
        contentResolver.query(
            FILES_URI, arrayOf(MediaStore.Files.FileColumns.DATA), selection, selectionArgs,
            "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val path = cursor.getString(0) ?: continue
                if (Trash.isInTrash(path) || (!showHiddenFiles && path.contains("/."))) {
                    continue
                }
                paths += path
            }
        }
        return paths
    }

    private fun onChangeObserved() {
        if (hasActiveObservers()) {
            loadValue()
        } else {
            isChangedWhileInactive = true
        }
    }

    override fun onActive() {
        if (isChangedWhileInactive) {
            isChangedWhileInactive = false
            loadValue()
        }
    }

    override fun close() {
        contentResolver.unregisterContentObserver(contentObserver)
        reloadRunnable.cancel()
        future?.cancel(true)
    }

    companion object {
        private val FILES_URI = MediaStore.Files.getContentUri("external")

        private const val RECENT_COUNT_MAX = 200
        private const val RECENT_SECONDS_MAX = 90 * 24 * 60 * 60L

        private val DOCUMENT_EXTENSIONS = listOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "txt",
            "md", "csv", "epub", "mobi"
        )
    }
}
