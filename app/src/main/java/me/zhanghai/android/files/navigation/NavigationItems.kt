/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.navigation

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.storage.StorageVolume
import androidx.annotation.DrawableRes
import androidx.annotation.Size
import androidx.annotation.StringRes
import java8.nio.file.Path
import java8.nio.file.Paths
import me.zhanghai.android.files.R
import me.zhanghai.android.files.analyzer.StorageAnalyzerActivity
import me.zhanghai.android.files.apps.AppsActivity
import me.zhanghai.android.files.compat.getDescriptionCompat
import me.zhanghai.android.files.compat.isPrimaryCompat
import me.zhanghai.android.files.compat.pathCompat
import me.zhanghai.android.files.file.JavaFile
import me.zhanghai.android.files.filelist.FileCollection
import me.zhanghai.android.files.filelist.toUserFriendlyString
import me.zhanghai.android.files.ftpserver.FtpServerActivity
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.storage.FileSystemRoot
import me.zhanghai.android.files.storage.Storage
import me.zhanghai.android.files.storage.StorageVolumeListLiveData
import me.zhanghai.android.files.trash.TrashActivity
import me.zhanghai.android.files.util.createIntent
import me.zhanghai.android.files.util.isMounted
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.supportsExternalStorageManager
import me.zhanghai.android.files.util.valueCompat

enum class NavigationSectionType(@StringRes val titleRes: Int) {
    STORAGE(R.string.navigation_section_storage),
    BOOKMARKS(R.string.navigation_section_bookmarks),
    COLLECTIONS(R.string.navigation_section_collections),
    TOOLBOX(R.string.navigation_section_toolbox)
}

class NavigationSection(val type: NavigationSectionType, val items: List<NavigationItem>)

val navigationSections: List<NavigationSection>
    get() =
        listOf(
            NavigationSection(
                NavigationSectionType.STORAGE,
                // Starting with R, we can get read/write access to non-primary storage volumes with
                // MANAGE_EXTERNAL_STORAGE. However before R, we only have read-only access to them
                // and need to use the Storage Access Framework instead, so hide them in this case
                // to avoid confusion.
                if (Environment::class.supportsExternalStorageManager()) {
                    storageItems + storageVolumeItems
                } else {
                    storageItems
                }
            ),
            NavigationSection(NavigationSectionType.BOOKMARKS, bookmarkDirectoryItems),
            NavigationSection(NavigationSectionType.COLLECTIONS, collectionItems),
            NavigationSection(NavigationSectionType.TOOLBOX, toolboxItems)
        ).filter { it.items.isNotEmpty() }

private val storageItems: List<NavigationItem>
    @Size(min = 0)
    get() =
        Settings.STORAGES.valueCompat.filter { it.isVisible }.map {
            if (it.path != null) PathStorageItem(it) else IntentStorageItem(it)
        }

private abstract class PathItem(val path: Path) : NavigationItem() {
    override fun isChecked(listener: Listener): Boolean =
        listener.currentCollection == null && listener.currentPath == path

    override fun onClick(listener: Listener) {
        if (this is NavigationRoot) {
            listener.navigateToRoot(path)
        } else {
            listener.navigateTo(path)
        }
        listener.closeNavigationDrawer()
    }
}

private class PathStorageItem(
    private val storage: Storage
) : PathItem(storage.path!!), NavigationRoot {
    init {
        require(storage.isVisible)
    }

    override val id: Long
        get() = storage.id

    override val iconRes: Int
        @DrawableRes
        get() = storage.iconRes

    override fun getTitle(context: Context): String = storage.getName(context)

    override fun getSubtitle(context: Context): String? =
        if (storage.linuxPath != null) null else storage.description

    override fun getStorageSpace(): StorageSpace? = storage.linuxPath?.let { loadStorageSpace(it) }

    override fun onLongClick(listener: Listener): Boolean {
        listener.launchIntent(storage.createEditIntent())
        return true
    }

    override fun getName(context: Context): String = getTitle(context)
}

private class IntentStorageItem(
    private val storage: Storage
) : NavigationItem() {
    init {
        require(storage.isVisible)
    }

    override val id: Long
        get() = storage.id

    override val iconRes: Int
        @DrawableRes
        get() = storage.iconRes

    override fun getTitle(context: Context): String = storage.getName(context)

    override fun onClick(listener: Listener) {
        listener.launchIntent(storage.createIntent()!!)
        listener.closeNavigationDrawer()
    }

    override fun onLongClick(listener: Listener): Boolean {
        listener.launchIntent(storage.createEditIntent())
        return true
    }
}

private val storageVolumeItems: List<NavigationItem>
    @Size(min = 0)
    get() =
        StorageVolumeListLiveData.valueCompat.filter { !it.isPrimaryCompat && it.isMounted }
            .map { StorageVolumeItem(it) }

private class StorageVolumeItem(
    private val storageVolume: StorageVolume
) : PathItem(Paths.get(storageVolume.pathCompat)), NavigationRoot {
    override val id: Long
        get() = storageVolume.hashCode().toLong()

    override val iconRes: Int
        @DrawableRes
        get() = R.drawable.sd_card_icon_white_24dp

    override fun getTitle(context: Context): String = storageVolume.getDescriptionCompat(context)

    override fun getStorageSpace(): StorageSpace? = loadStorageSpace(storageVolume.pathCompat)

    override fun getName(context: Context): String = getTitle(context)
}

private fun loadStorageSpace(linuxPath: String): StorageSpace? {
    var totalSpace = JavaFile.getTotalSpace(linuxPath)
    val freeSpace: Long
    when {
        totalSpace != 0L -> freeSpace = JavaFile.getFreeSpace(linuxPath)
        linuxPath == FileSystemRoot.LINUX_PATH -> {
            // Root directory may not be an actual partition on legacy Android versions (can be
            // a ramdisk instead). On modern Android the system partition will be mounted as
            // root instead so let's try with the system partition again.
            // @see https://source.android.com/devices/bootloader/system-as-root
            val systemPath = Environment.getRootDirectory().path
            totalSpace = JavaFile.getTotalSpace(systemPath)
            freeSpace = JavaFile.getFreeSpace(systemPath)
        }
        else -> freeSpace = 0
    }
    if (totalSpace == 0L) {
        return null
    }
    return StorageSpace(totalSpace, freeSpace)
}

private val bookmarkDirectoryItems: List<NavigationItem>
    @Size(min = 0)
    get() = Settings.BOOKMARK_DIRECTORIES.valueCompat.map { BookmarkDirectoryItem(it) }

private class BookmarkDirectoryItem(
    private val bookmarkDirectory: BookmarkDirectory
) : PathItem(bookmarkDirectory.path) {
    // We cannot simply use super.getId() because different bookmark directories may have
    // the same path.
    override val id: Long
        get() = bookmarkDirectory.id

    override val iconRes: Int
        @DrawableRes
        get() =
            @Suppress("DEPRECATION")
            if (path == Paths.get(
                    Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS
                    ).path
                )) {
                R.drawable.download_icon_white_24dp
            } else {
                R.drawable.directory_icon_white_24dp
            }

    override fun getTitle(context: Context): String = bookmarkDirectory.name

    override fun getSubtitle(context: Context): String? = path.parent?.toUserFriendlyString()

    override fun onLongClick(listener: Listener): Boolean {
        listener.launchIntent(
            EditBookmarkDirectoryDialogActivity::class.createIntent()
                .putArgs(EditBookmarkDirectoryDialogFragment.Args(bookmarkDirectory))
        )
        return true
    }
}

private val collectionItems: List<NavigationItem>
    get() =
        FileCollection.entries.filter { it != FileCollection.HIDDEN }.map { CollectionItem(it) } +
            listOf(
                IntentMenuItem(
                    R.drawable.apps_icon_white_24dp, R.string.apps_title,
                    AppsActivity::class.createIntent()
                ),
                IntentMenuItem(
                    R.drawable.trash_icon_white_24dp, R.string.trash_title,
                    TrashActivity::class.createIntent()
                )
            )

private val toolboxItems: List<NavigationItem>
    get() = listOf(
        IntentMenuItem(
            R.drawable.analyzer_icon_white_24dp, R.string.analyzer_title,
            StorageAnalyzerActivity::class.createIntent()
        ),
        CollectionItem(FileCollection.HIDDEN),
        IntentMenuItem(
            R.drawable.shared_directory_icon_white_24dp, R.string.navigation_ftp_server,
            FtpServerActivity::class.createIntent()
        )
    )

private class CollectionItem(
    private val collection: FileCollection
) : MenuItem(collection.iconRes, collection.titleRes) {
    override val id: Long
        get() = "FileCollection.${collection.name}".hashCode().toLong()

    override fun isChecked(listener: Listener): Boolean = listener.currentCollection == collection

    override fun onClick(listener: Listener) {
        listener.showCollection(collection)
        listener.closeNavigationDrawer()
    }
}

private abstract class MenuItem(
    @DrawableRes override val iconRes: Int,
    @StringRes val titleRes: Int
) : NavigationItem() {
    override fun getTitle(context: Context): String = context.getString(titleRes)
}

private class IntentMenuItem(
    @DrawableRes iconRes: Int,
    @StringRes titleRes: Int,
    private val intent: Intent
) : MenuItem(iconRes, titleRes) {
    override val id: Long
        get() = intent.component.hashCode().toLong()

    override fun onClick(listener: Listener) {
        listener.launchIntent(intent)
        listener.closeNavigationDrawer()
    }
}
