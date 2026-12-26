package me.zhanghai.android.files.trash

import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java8.nio.file.Paths
import java.io.IOException
import java.time.Instant
import me.zhanghai.android.files.R
import me.zhanghai.android.files.file.FileItem
import me.zhanghai.android.files.file.fileSize
import me.zhanghai.android.files.file.formatLong
import me.zhanghai.android.files.file.icon
import me.zhanghai.android.files.file.iconRes
import me.zhanghai.android.files.file.loadFileItem
import me.zhanghai.android.files.filejob.FileJobService
import me.zhanghai.android.files.ui.TileItem
import me.zhanghai.android.files.ui.TileListFragment
import me.zhanghai.android.files.util.Stateful
import me.zhanghai.android.files.util.StatefulLoader
import me.zhanghai.android.files.util.getIconTileColor

class TrashFragment : TileListFragment() {
    private val viewModel by viewModels<TrashViewModel>()

    private var entries = emptyList<TrashEntry>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.loader.liveData.observe(viewLifecycleOwner) { onItemsChanged(it) }
        FileJobService.finishedJobLiveData.observe(viewLifecycleOwner) { viewModel.reload() }
    }

    override fun onStart() {
        super.onStart()

        viewModel.reload()
    }

    private fun onItemsChanged(stateful: Stateful<List<Pair<TrashEntry, FileItem>>>) {
        val context = requireContext()
        val items = stateful.value ?: emptyList()
        entries = items.map { it.first }
        setItems(
            stateful, items.map { (entry, file) ->
                TileItem(
                    entry.name, entry.originalDirectory,
                    if (file.attributes.isDirectory) {
                        Instant.ofEpochMilli(entry.trashedAtMillis).formatLong()
                    } else {
                        file.attributes.fileSize.formatHumanReadable(context)
                    }, file.mimeType.iconRes, context.getIconTileColor(file.mimeType.icon)
                ) { showEntryDialog(entry) }
            }, R.string.trash_empty
        )
        requireActivity().invalidateOptionsMenu()
    }

    private fun showEntryDialog(entry: TrashEntry) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(entry.name)
            .setMessage(
                getString(R.string.trash_item_message_format, entry.originalDirectory) + "\n" +
                    Instant.ofEpochMilli(entry.trashedAtMillis).formatLong()
            )
            .setPositiveButton(R.string.trash_restore) { _, _ -> restore(listOf(entry)) }
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.trash_delete_permanently) { _, _ -> delete(listOf(entry)) }
            .show()
    }

    private fun restore(entries: List<TrashEntry>) {
        FileJobService.restoreFromTrash(entries, requireContext())
    }

    private fun delete(entries: List<TrashEntry>) {
        FileJobService.delete(entries.map { Paths.get(it.entryDirectory) }, requireContext())
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)

        inflater.inflate(R.menu.trash, menu)
    }

    override fun onPrepareOptionsMenu(menu: Menu) {
        super.onPrepareOptionsMenu(menu)

        menu.findItem(R.id.action_empty_trash).isVisible = entries.isNotEmpty()
        menu.findItem(R.id.action_restore_all).isVisible = entries.isNotEmpty()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_empty_trash -> {
                val entries = entries
                MaterialAlertDialogBuilder(requireContext())
                    .setMessage(R.string.trash_empty_message)
                    .setPositiveButton(R.string.trash_empty_action) { _, _ -> delete(entries) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
                true
            }
            R.id.action_restore_all -> {
                restore(entries)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
}

class TrashViewModel : ViewModel() {
    val loader = StatefulLoader<List<Pair<TrashEntry, FileItem>>>()

    fun reload() {
        loader.load {
            Trash.getEntries().mapNotNull {
                try {
                    it to it.path.loadFileItem()
                } catch (e: IOException) {
                    e.printStackTrace()
                    null
                }
            }
        }
    }

    override fun onCleared() {
        loader.cancel()
    }
}
