package me.zhanghai.android.files.ui

import android.content.pm.ApplicationInfo
import android.view.ViewGroup
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import me.zhanghai.android.files.databinding.TileItemBinding
import me.zhanghai.android.files.util.layoutInflater
import me.zhanghai.android.files.util.setIconTileColor

class TileItem(
    val title: String,
    val subtitle: String?,
    val endText: String? = null,
    @DrawableRes val iconRes: Int = 0,
    @ColorInt val tileColor: Int = 0,
    /** Shows the icon of this app instead. */
    val applicationInfo: ApplicationInfo? = null,
    /** Percentage for a bar below the title. */
    val percent: Int? = null,
    val onClick: () -> Unit
)

/** A plain list of rows that look the same as files in the file list. */
class TileListAdapter : SimpleAdapter<TileItem, TileListAdapter.ViewHolder>() {
    override val hasStableIds: Boolean
        get() = false

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(TileItemBinding.inflate(parent.context.layoutInflater, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val binding = holder.binding
        binding.root.setOnClickListener { item.onClick() }
        val applicationInfo = item.applicationInfo
        binding.iconTile.isVisible = applicationInfo == null
        binding.appIconImage.dispose()
        binding.appIconImage.setImageDrawable(null)
        if (applicationInfo != null) {
            binding.appIconImage.load(applicationInfo)
        } else {
            binding.iconTile.setIconTileColor(item.tileColor)
            binding.iconImage.setImageResource(item.iconRes)
        }
        binding.titleText.text = item.title
        binding.progress.isVisible = item.percent != null
        item.percent?.let { binding.progress.progress = it }
        binding.subtitleText.text = item.subtitle
        binding.endText.text = item.endText
    }

    class ViewHolder(val binding: TileItemBinding) : RecyclerView.ViewHolder(binding.root)
}
