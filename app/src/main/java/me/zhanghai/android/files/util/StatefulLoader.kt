package me.zhanghai.android.files.util

import android.os.AsyncTask
import androidx.annotation.MainThread
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future

/** Runs only the latest load in background, and keeps the previous value while loading. */
class StatefulLoader<T> {
    private val _liveData = MutableLiveData<Stateful<T>>()
    val liveData: LiveData<Stateful<T>> = _liveData

    private var future: Future<*>? = null

    @MainThread
    fun load(clear: Boolean = false, block: () -> T) {
        cancel()
        val oldValue = if (clear) null else _liveData.value?.value
        _liveData.value = Loading(oldValue)
        future = (AsyncTask.THREAD_POOL_EXECUTOR as ExecutorService).submit {
            val value = try {
                Success(block())
            } catch (e: Exception) {
                Failure(oldValue, e)
            }
            if (!Thread.currentThread().isInterrupted) {
                _liveData.postValue(value)
            }
        }
    }

    @MainThread
    fun cancel() {
        future?.cancel(true)
        future = null
    }
}
