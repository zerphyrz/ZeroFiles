package me.zhanghai.android.files.trash

import java8.nio.file.Path
import java8.nio.file.Paths
import java.io.File

class TrashEntry(
    val entryDirectory: String,
    private val file: String,
    val originalDirectory: String,
    val trashedAtMillis: Long
) {
    val path: Path
        get() = Paths.get(file)

    val name: String
        get() = File(file).name
}
