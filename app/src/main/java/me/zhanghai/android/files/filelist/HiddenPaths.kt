package me.zhanghai.android.files.filelist

import java8.nio.file.Path
import me.zhanghai.android.files.provider.linux.isLinuxPath
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.util.valueCompat

/** Files on device that the user chose to keep out of the file list of this app. */
object HiddenPaths {
    fun canHide(path: Path): Boolean = path.isLinuxPath

    operator fun contains(path: Path): Boolean =
        path.isLinuxPath && path.toString() in Settings.HIDDEN_PATHS.valueCompat

    fun hide(paths: Collection<Path>) {
        val hiddenPaths = Settings.HIDDEN_PATHS.valueCompat
        Settings.HIDDEN_PATHS.putValue((hiddenPaths + paths.map { it.toString() }).distinct())
    }

    fun unhide(paths: Collection<Path>) {
        Settings.HIDDEN_PATHS.putValue(
            Settings.HIDDEN_PATHS.valueCompat - paths.map { it.toString() }.toSet()
        )
    }
}
