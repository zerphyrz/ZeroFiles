package me.zhanghai.android.files.apps

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.format.Formatter
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java8.nio.file.Paths
import java.io.File
import java.text.Collator
import me.zhanghai.android.files.R
import me.zhanghai.android.files.app.packageManager
import me.zhanghai.android.files.filejob.FileJobService
import me.zhanghai.android.files.ui.TileItem
import me.zhanghai.android.files.ui.TileListFragment
import me.zhanghai.android.files.util.StatefulLoader
import me.zhanghai.android.files.util.showToast
import me.zhanghai.android.files.util.startActivitySafe
import me.zhanghai.android.libarchive.Archive

class AppsFragment : TileListFragment() {
    private val viewModel by viewModels<AppsViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.loader.liveData.observe(viewLifecycleOwner) { updateItems() }
    }

    override fun onStart() {
        super.onStart()

        // An app may have been uninstalled.
        viewModel.reload()
    }

    private fun updateItems() {
        val stateful = viewModel.loader.liveData.value ?: return
        val context = requireContext()
        val items = (stateful.value ?: emptyList())
            .filter { viewModel.showSystemApps || !it.isSystem }
            .filter {
                it.label.contains(viewModel.query, true) ||
                    it.applicationInfo.packageName.contains(viewModel.query, true)
            }
            .map {
                TileItem(
                    it.label, it.applicationInfo.packageName,
                    Formatter.formatShortFileSize(context, it.size),
                    applicationInfo = it.applicationInfo
                ) { showAppDialog(it) }
            }
        setItems(stateful, items, R.string.apps_empty)
        binding.toolbar.subtitle = if (items.isNotEmpty()) items.size.toString() else null
    }

    private fun showAppDialog(app: AppItem) {
        val packageName = app.applicationInfo.packageName
        val packageUri = Uri.fromParts("package", packageName, null)
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val actions = listOfNotNull(
            launchIntent?.let { R.string.apps_open to { startActivitySafe(it) } },
            R.string.apps_info to {
                startActivitySafe(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                )
            },
            R.string.apps_back_up to { backUp(app) },
            if (!app.isSystem) {
                R.string.apps_uninstall to {
                    startActivitySafe(Intent(Intent.ACTION_DELETE, packageUri))
                }
            } else {
                null
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(app.label)
            .setItems(actions.map { getString(it.first) }.toTypedArray()) { _, which ->
                actions[which].second()
            }
            .show()
    }

    private fun backUp(app: AppItem) {
        val applicationInfo = app.applicationInfo
        val directory = File(
            @Suppress("DEPRECATION")
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Apps"
        )
        directory.mkdirs()
        val versionName = try {
            packageManager.getPackageInfo(applicationInfo.packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        val baseName = listOfNotNull(app.label, versionName).joinToString("_")
            .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]"), "_")
        val splitPaths = applicationInfo.splitSourceDirs
        val context = requireContext()
        val target: File
        if (splitPaths.isNullOrEmpty()) {
            target = File(directory, "$baseName.apk")
            FileJobService.save(
                Paths.get(applicationInfo.sourceDir), Paths.get(target.path), context
            )
        } else {
            // An app that was installed as a set of split APKs only works with all of them.
            target = File(directory, "$baseName.apks")
            FileJobService.archive(
                (listOf(applicationInfo.sourceDir) + splitPaths).map { Paths.get(it) },
                Paths.get(target.path), Archive.FORMAT_ZIP, Archive.FILTER_NONE, null, context
            )
        }
        showToast(getString(R.string.apps_back_up_started_format, target.path))
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)

        inflater.inflate(R.menu.apps, menu)
        menu.findItem(R.id.action_show_system).isChecked = viewModel.showSystemApps
        val searchItem = menu.findItem(R.id.action_search)
        val searchView = searchItem.actionView as SearchView
        val query = viewModel.query
        if (query.isNotEmpty()) {
            searchItem.expandActionView()
            searchView.setQuery(query, false)
        }
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean = false

            override fun onQueryTextChange(newText: String): Boolean {
                viewModel.query = newText
                updateItems()
                return true
            }
        })
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        when (item.itemId) {
            R.id.action_show_system -> {
                viewModel.showSystemApps = !viewModel.showSystemApps
                item.isChecked = viewModel.showSystemApps
                updateItems()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
}

class AppItem(val applicationInfo: ApplicationInfo, val label: String, val size: Long) {
    val isSystem: Boolean
        get() = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
}

class AppsViewModel : ViewModel() {
    val loader = StatefulLoader<List<AppItem>>()

    var showSystemApps = false
    var query = ""

    fun reload() {
        loader.load {
            val collator = Collator.getInstance()
            packageManager.getInstalledApplications(0)
                .map { info ->
                    val paths = listOf(info.sourceDir) + (info.splitSourceDirs ?: emptyArray())
                    AppItem(
                        info, info.loadLabel(packageManager).toString(),
                        paths.sumOf { path -> path?.let { File(it).length() } ?: 0L }
                    )
                }
                .sortedWith { app1, app2 -> collator.compare(app1.label, app2.label) }
        }
    }

    override fun onCleared() {
        loader.cancel()
    }
}
