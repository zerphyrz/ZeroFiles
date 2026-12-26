/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.navigation

import android.view.ViewGroup
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import me.zhanghai.android.files.R
import me.zhanghai.android.files.about.AboutActivity
import me.zhanghai.android.files.databinding.NavigationHeaderItemBinding
import me.zhanghai.android.files.databinding.NavigationItemBinding
import me.zhanghai.android.files.databinding.NavigationSectionItemBinding
import me.zhanghai.android.files.file.asFileSize
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.settings.SettingsActivity
import me.zhanghai.android.files.storage.AddStorageDialogActivity
import me.zhanghai.android.files.ui.CheckableItemBackground
import me.zhanghai.android.files.ui.SimpleAdapter
import me.zhanghai.android.files.util.createIntent
import me.zhanghai.android.files.util.getPrimaryColor
import me.zhanghai.android.files.util.layoutInflater
import me.zhanghai.android.files.util.setIconTileColor
import me.zhanghai.android.files.util.valueCompat

class NavigationListAdapter(
    private val listener: NavigationItem.Listener
) : SimpleAdapter<NavigationListAdapter.Row, RecyclerView.ViewHolder>() {
    private var sections = emptyList<NavigationSection>()

    var insetTop = 0
        set(value) {
            if (field == value) {
                return
            }
            field = value
            notifyItemChanged(0)
        }

    fun setSections(sections: List<NavigationSection>) {
        this.sections = sections
        replace(createRows())
    }

    private fun createRows(): List<Row> {
        val collapsedSections = Settings.NAVIGATION_COLLAPSED_SECTIONS.valueCompat
        return mutableListOf<Row>().apply {
            add(Row.Header)
            for (section in sections) {
                val isCollapsed = section.type.name in collapsedSections
                add(Row.Section(section.type, isCollapsed))
                if (!isCollapsed) {
                    section.items.mapIndexedTo(this) { index, item ->
                        Row.Item(item, index < section.items.size - 1)
                    }
                }
            }
        }
    }

    private fun toggleSection(type: NavigationSectionType) {
        val collapsedSections = Settings.NAVIGATION_COLLAPSED_SECTIONS.valueCompat
        Settings.NAVIGATION_COLLAPSED_SECTIONS.putValue(
            if (type.name in collapsedSections) {
                collapsedSections - type.name
            } else {
                collapsedSections + type.name
            }
        )
        replace(createRows())
    }

    fun notifyCheckedChanged() {
        notifyItemRangeChanged(0, itemCount, PAYLOAD_CHECKED_CHANGED)
    }

    override val hasStableIds: Boolean
        get() = true

    override fun getItemId(position: Int): Long =
        when (val row = getItem(position)) {
            is Row.Header -> Long.MIN_VALUE
            is Row.Section -> Long.MIN_VALUE + 1 + row.type.ordinal
            is Row.Item -> row.item.id
        }

    override fun getItemViewType(position: Int): Int =
        when (getItem(position)) {
            is Row.Header -> ViewType.HEADER
            is Row.Section -> ViewType.SECTION
            is Row.Item -> ViewType.ITEM
        }.ordinal

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = parent.context.layoutInflater
        return when (ViewType.entries[viewType]) {
            ViewType.HEADER ->
                HeaderHolder(NavigationHeaderItemBinding.inflate(inflater, parent, false)).apply {
                    binding.settingsButton.setOnClickListener {
                        listener.launchIntent(SettingsActivity::class.createIntent())
                        listener.closeNavigationDrawer()
                    }
                    val menu = PopupMenu(binding.menuButton.context, binding.menuButton).apply {
                        inflate(R.menu.navigation_header)
                        setOnMenuItemClickListener {
                            when (it.itemId) {
                                R.id.action_add_storage ->
                                    listener.launchIntent(
                                        AddStorageDialogActivity::class.createIntent()
                                    )
                                R.id.action_about -> {
                                    listener.launchIntent(AboutActivity::class.createIntent())
                                    listener.closeNavigationDrawer()
                                }
                            }
                            true
                        }
                    }
                    binding.menuButton.setOnClickListener { menu.show() }
                }
            ViewType.SECTION ->
                SectionHolder(NavigationSectionItemBinding.inflate(inflater, parent, false))
            ViewType.ITEM ->
                ItemHolder(NavigationItemBinding.inflate(inflater, parent, false)).apply {
                    binding.itemLayout.background =
                        CheckableItemBackground.create(0f, 0f, binding.itemLayout.context)
                }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        throw UnsupportedOperationException()
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: List<Any>
    ) {
        when (val row = getItem(position)) {
            is Row.Header -> (holder as HeaderHolder).binding.root.updatePadding(top = insetTop)
            is Row.Section -> bindSection((holder as SectionHolder).binding, row)
            is Row.Item -> bindItem((holder as ItemHolder).binding, row, payloads)
        }
    }

    private fun bindSection(binding: NavigationSectionItemBinding, row: Row.Section) {
        binding.titleText.setText(row.type.titleRes)
        binding.expandImage.rotation = if (row.isCollapsed) 0f else 180f
        binding.root.setOnClickListener { toggleSection(row.type) }
    }

    private fun bindItem(binding: NavigationItemBinding, row: Row.Item, payloads: List<Any>) {
        val item = row.item
        binding.itemLayout.isChecked = item.isChecked(listener)
        if (payloads.isNotEmpty()) {
            return
        }
        val context = binding.root.context
        binding.itemLayout.setOnClickListener { item.onClick(listener) }
        binding.itemLayout.setOnLongClickListener { item.onLongClick(listener) }
        binding.iconTile.setIconTileColor(context.getPrimaryColor())
        binding.iconImage.setImageDrawable(item.getIcon(context))
        binding.titleText.text = item.getTitle(context)
        val space = if (Settings.SHOW_FREE_SPACE.valueCompat) item.getStorageSpace() else null
        binding.spaceLayout.isVisible = space != null
        if (space != null) {
            val percent = space.usedPercent
            binding.spaceProgress.progress = percent
            binding.spacePercentText.text =
                context.getString(R.string.navigation_percent_format, percent)
            binding.subtitleText.text = context.getString(
                R.string.navigation_storage_subtitle_format,
                space.freeSpace.asFileSize().formatHumanReadable(context),
                space.totalSpace.asFileSize().formatHumanReadable(context)
            )
        } else {
            binding.subtitleText.text = item.getSubtitle(context)
        }
        binding.divider.isVisible = row.hasDivider
    }

    companion object {
        private val PAYLOAD_CHECKED_CHANGED = Any()
    }

    sealed class Row {
        object Header : Row()

        class Section(val type: NavigationSectionType, val isCollapsed: Boolean) : Row()

        class Item(val item: NavigationItem, val hasDivider: Boolean) : Row()
    }

    private enum class ViewType {
        HEADER,
        SECTION,
        ITEM
    }

    private class HeaderHolder(
        val binding: NavigationHeaderItemBinding
    ) : RecyclerView.ViewHolder(binding.root)

    private class SectionHolder(
        val binding: NavigationSectionItemBinding
    ) : RecyclerView.ViewHolder(binding.root)

    private class ItemHolder(
        val binding: NavigationItemBinding
    ) : RecyclerView.ViewHolder(binding.root)
}
