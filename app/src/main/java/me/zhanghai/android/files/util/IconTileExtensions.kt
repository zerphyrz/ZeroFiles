package me.zhanghai.android.files.util

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import androidx.annotation.ColorInt
import me.zhanghai.android.files.R
import me.zhanghai.android.files.compat.getColorCompat
import me.zhanghai.android.files.file.MimeTypeIcon
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.theme.custom.ThemeColor
import me.zhanghai.android.files.ui.IconColorScheme

/** The color for icon tiles. The default theme color stands for a neutral grey here. */
@ColorInt
fun Context.getPrimaryColor(color: ThemeColor = Settings.PRIMARY_COLOR.valueCompat): Int =
    getColorCompat(
        if (color == ThemeColor.COLOR_PRIMARY) R.color.icon_tile_default else color.resourceId
    )

@ColorInt
fun Context.getIconTileColor(icon: MimeTypeIcon): Int {
    if (Settings.ICON_COLOR_SCHEME.valueCompat == IconColorScheme.SINGLE) {
        return getPrimaryColor()
    }
    val colorRes = when (icon) {
        MimeTypeIcon.APK -> R.color.material_green_600
        MimeTypeIcon.ARCHIVE -> R.color.material_brown_500
        MimeTypeIcon.AUDIO -> R.color.material_deep_orange_500
        MimeTypeIcon.CALENDAR, MimeTypeIcon.CONTACT, MimeTypeIcon.EMAIL ->
            R.color.material_cyan_700
        MimeTypeIcon.CODE, MimeTypeIcon.CERTIFICATE, MimeTypeIcon.FONT -> R.color.material_teal_500
        MimeTypeIcon.DOCUMENT, MimeTypeIcon.WORD, MimeTypeIcon.TEXT, MimeTypeIcon.EBOOK ->
            R.color.material_blue_600
        MimeTypeIcon.SPREADSHEET, MimeTypeIcon.EXCEL -> R.color.material_green_700
        MimeTypeIcon.PRESENTATION, MimeTypeIcon.POWERPOINT -> R.color.material_orange_800
        MimeTypeIcon.IMAGE -> R.color.material_purple_500
        MimeTypeIcon.PDF -> R.color.material_red_700
        MimeTypeIcon.VIDEO -> R.color.material_pink_600
        MimeTypeIcon.DIRECTORY, MimeTypeIcon.GENERIC -> return getPrimaryColor()
    }
    return getColorCompat(colorRes)
}

fun View.setIconTileColor(@ColorInt color: Int) {
    clipToOutline = true
    backgroundTintList = ColorStateList.valueOf(color)
}
