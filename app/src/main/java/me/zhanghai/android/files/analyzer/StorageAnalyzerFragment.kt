package me.zhanghai.android.files.analyzer

import android.os.Bundle
import android.text.format.Formatter
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.viewModels
import java8.nio.file.Paths
import me.zhanghai.android.files.R
import me.zhanghai.android.files.file.MimeType
import me.zhanghai.android.files.file.MimeTypeIcon
import me.zhanghai.android.files.file.guessFromPath
import me.zhanghai.android.files.file.icon
import me.zhanghai.android.files.filelist.FileListActivity
import me.zhanghai.android.files.filelist.OpenFileActivity
import me.zhanghai.android.files.ui.TileItem
import me.zhanghai.android.files.ui.TileListFragment
import me.zhanghai.android.files.util.Loading
import me.zhanghai.android.files.util.Stateful
import me.zhanghai.android.files.util.addOnBackPressedCallback
import me.zhanghai.android.files.util.getIconTileColor
import me.zhanghai.android.files.util.startActivitySafe

class StorageAnalyzerFragment : TileListFragment() {
    private val viewModel by viewModels<StorageAnalyzerViewModel>()

    private val onBackPressedCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            viewModel.navigateUp()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        addOnBackPressedCallback(onBackPressedCallback)
        viewModel.loader.liveData.observe(viewLifecycleOwner) { onItemsChanged(it) }
    }

    private fun onItemsChanged(stateful: Stateful<List<StorageUsage>>) {
        onBackPressedCallback.isEnabled = viewModel.canNavigateUp
        val context = requireContext()
        val usages = stateful.value ?: emptyList()
        val totalSize = usages.sumOf { it.size }
        binding.toolbar.title =
            viewModel.currentTitle ?: getString(R.string.analyzer_title)
        binding.toolbar.subtitle = if (stateful is Loading) {
            getString(R.string.analyzer_loading)
        } else {
            Formatter.formatShortFileSize(context, totalSize)
        }
        setItems(
            stateful, usages.map { usage ->
                val percent = if (totalSize > 0) (usage.size * 100.0 / totalSize) else 0.0
                val icon = if (usage.isDirectory) {
                    MimeTypeIcon.DIRECTORY
                } else {
                    MimeType.guessFromPath(usage.path).icon
                }
                TileItem(
                    usage.name, Formatter.formatShortFileSize(context, usage.size),
                    "%.1f%%".format(percent), icon.resourceId, context.getIconTileColor(icon),
                    percent = percent.toInt()
                ) { onUsageClick(usage) }
            }, R.string.analyzer_empty
        )
        requireActivity().invalidateOptionsMenu()
    }

    private fun onUsageClick(usage: StorageUsage) {
        if (usage.isDirectory) {
            viewModel.navigateTo(usage)
        } else {
            startActivitySafe(
                OpenFileActivity.createIntent(
                    Paths.get(usage.path), MimeType.guessFromPath(usage.path)
                )
            )
        }
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)

        inflater.inflate(R.menu.storage_analyzer, menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu) {
        super.onPrepareOptionsMenu(menu)

        menu.findItem(R.id.action_open_folder).isVisible = viewModel.currentPath != null
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_open_folder -> {
                viewModel.currentPath?.let {
                    startActivitySafe(FileListActivity.createViewIntent(Paths.get(it)))
                }
                true
            }
            R.id.action_refresh -> {
                viewModel.refresh()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
}
