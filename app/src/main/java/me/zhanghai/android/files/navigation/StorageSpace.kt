package me.zhanghai.android.files.navigation

class StorageSpace(val totalSpace: Long, val freeSpace: Long) {
    val usedPercent: Int
        get() =
            if (totalSpace > 0) {
                ((totalSpace - freeSpace) * 100.0 / totalSpace).toInt().coerceIn(0, 100)
            } else {
                0
            }
}
