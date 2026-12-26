package me.zhanghai.android.files.trash

enum class TrashAutoDelete(val days: Int?) {
    NEVER(null),
    DAYS_7(7),
    DAYS_30(30),
    DAYS_90(90)
}
