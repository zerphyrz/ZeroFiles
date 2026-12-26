package me.zhanghai.android.files.theme.custom

import android.content.Context
import android.util.AttributeSet
import me.zhanghai.android.files.colorpicker.ColorPreferenceDialogFragment
import com.takisoft.preferencex.PreferenceFragmentCompat
import me.zhanghai.android.files.util.getPrimaryColor

class PrimaryColorPreference(
    context: Context,
    attrs: AttributeSet?
) : ThemeColorPreference(context, attrs) {
    override val isValueBoundOnce: Boolean
        get() = false

    override fun createEntryValues(): IntArray =
        ThemeColor.entries.map { context.getPrimaryColor(it) }.toIntArray()

    companion object {
        init {
            PreferenceFragmentCompat.registerPreferenceFragment(
                PrimaryColorPreference::class.java, ColorPreferenceDialogFragment::class.java
            )
        }
    }
}
