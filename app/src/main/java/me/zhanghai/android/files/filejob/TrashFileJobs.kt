package me.zhanghai.android.files.filejob

import androidx.annotation.PluralsRes
import java8.nio.file.Path
import java.io.IOException
import java.io.InterruptedIOException
import me.zhanghai.android.files.R
import me.zhanghai.android.files.trash.Trash
import me.zhanghai.android.files.trash.TrashEntry
import me.zhanghai.android.files.util.getQuantityString
import me.zhanghai.android.files.util.showToast

/** Moves files to the trash bin on their storage volume, never copying or deleting anything. */
class TrashFileJob(private val paths: List<Path>) : FileJob() {
    @Throws(IOException::class)
    override fun run() {
        runForEach(paths, R.plurals.trash_move_failed_format) { Trash.moveToTrash(it) }
    }
}

class RestoreFromTrashFileJob(private val entries: List<TrashEntry>) : FileJob() {
    @Throws(IOException::class)
    override fun run() {
        runForEach(entries, R.plurals.trash_restore_failed_format) { Trash.restore(it) }
    }
}

@Throws(InterruptedIOException::class)
private fun <T> FileJob.runForEach(
    items: List<T>,
    @PluralsRes failedMessageRes: Int,
    action: (T) -> Unit
) {
    var failedCount = 0
    for (item in items) {
        if (Thread.interrupted()) {
            throw InterruptedIOException()
        }
        try {
            action(item)
        } catch (e: InterruptedIOException) {
            throw e
        } catch (e: IOException) {
            e.printStackTrace()
            ++failedCount
        }
    }
    if (failedCount > 0) {
        service.showToast(service.getQuantityString(failedMessageRes, failedCount, failedCount))
    }
}
