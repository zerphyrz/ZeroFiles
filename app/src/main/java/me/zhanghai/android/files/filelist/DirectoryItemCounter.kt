package me.zhanghai.android.files.filelist

import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.TextView
import androidx.annotation.MainThread
import java8.nio.file.Path
import java.io.File
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import me.zhanghai.android.files.R
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.provider.linux.isLinuxPath
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.util.getQuantityString
import me.zhanghai.android.files.util.valueCompat

/**
 * Loads the number of items in local directories in background and shows it in a text view.
 *
 * This deliberately uses [File] so that it never triggers root access or network traffic.
 */
object DirectoryItemCounter {
    private data class Key(val path: Path, val lastModified: Long, val countHidden: Boolean)

    private const val COUNT_UNKNOWN = -1

    private val cache = LruCache<Key, Int>(2000)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = ThreadPoolExecutor(
        2, 2, 10, TimeUnit.SECONDS, LinkedBlockingDeque()
    ) { Thread(it, "DirectoryItemCounter") }.apply { allowCoreThreadTimeOut(true) }

    @MainThread
    fun bind(textView: TextView, file: FileItem) {
        val path = file.path
        if (!path.isLinuxPath) {
            return
        }
        val key = Key(
            path, file.attributes.lastModifiedTime().toMillis(),
            Settings.FILE_LIST_SHOW_HIDDEN_FILES.valueCompat
        )
        val cachedCount = cache.get(key)
        if (cachedCount != null) {
            setCount(textView, cachedCount)
            return
        }
        textView.tag = key
        val javaFile = path.toFile()
        executor.execute {
            // Skip the work if the view has been scrolled away already.
            if (textView.tag != key) {
                return@execute
            }
            val names = javaFile.list()
            val count = when {
                names == null -> COUNT_UNKNOWN
                key.countHidden -> names.size
                else -> names.count { !it.startsWith(".") }
            }
            cache.put(key, count)
            mainHandler.post {
                if (textView.tag == key) {
                    setCount(textView, count)
                }
            }
        }
    }

    private fun setCount(textView: TextView, count: Int) {
        textView.text = if (count == COUNT_UNKNOWN) {
            null
        } else {
            textView.context.getQuantityString(
                R.plurals.file_item_directory_count_format, count, count
            )
        }
    }
}
