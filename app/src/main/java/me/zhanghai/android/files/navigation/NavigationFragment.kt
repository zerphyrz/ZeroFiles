/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.navigation

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import java8.nio.file.Path
import me.zhanghai.android.files.databinding.NavigationFragmentBinding
import me.zhanghai.android.files.filelist.FileCollection
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.theme.custom.ThemeColor
import me.zhanghai.android.files.util.startActivitySafe

class NavigationFragment : Fragment(), NavigationItem.Listener {
    private lateinit var binding: NavigationFragmentBinding

    private lateinit var adapter: NavigationListAdapter

    lateinit var listener: Listener

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View =
        NavigationFragmentBinding.inflate(inflater, container, false)
            .also { binding = it }
            .root

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        binding.recyclerView.setHasFixedSize(true)
        // TODO: Needed?
        //binding.recyclerView.setItemAnimator(new NoChangeAnimationItemAnimator())
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        adapter = NavigationListAdapter(this)
        binding.recyclerView.adapter = adapter
        binding.recyclerView.onInsetTopChanged = { adapter.insetTop = it }

        val viewLifecycleOwner = viewLifecycleOwner
        NavigationItemListLiveData.observe(viewLifecycleOwner) { onNavigationItemsChanged(it) }
        listener.observeCurrentPath(viewLifecycleOwner) { onCurrentPathChanged(it) }
        listener.observeCurrentCollection(viewLifecycleOwner) { adapter.notifyCheckedChanged() }
        Settings.PRIMARY_COLOR.observe(viewLifecycleOwner, this::onPrimaryColorChanged)
        Settings.SHOW_FREE_SPACE.observe(viewLifecycleOwner, this::onShowFreeSpaceChanged)
    }

    override fun onStart() {
        super.onStart()

        // Free space may have changed.
        adapter.notifyDataSetChanged()
    }

    private fun onNavigationItemsChanged(sections: List<NavigationSection>) {
        adapter.setSections(sections)
    }

    private fun onPrimaryColorChanged(primaryColor: ThemeColor) {
        adapter.notifyDataSetChanged()
    }

    private fun onShowFreeSpaceChanged(showFreeSpace: Boolean) {
        adapter.notifyDataSetChanged()
    }

    private fun onCurrentPathChanged(path: Path) {
        adapter.notifyCheckedChanged()
    }

    override val currentPath: Path
        get() = listener.currentPath

    override val currentCollection: FileCollection?
        get() = listener.currentCollection

    override fun showCollection(collection: FileCollection) {
        listener.showCollection(collection)
    }

    override fun navigateTo(path: Path) {
        listener.navigateTo(path)
    }

    override fun navigateToRoot(path: Path) {
        listener.navigateToRoot(path)
    }

    override fun launchIntent(intent: Intent) {
        startActivitySafe(intent)
    }

    override fun closeNavigationDrawer() {
        listener.closeNavigationDrawer()
    }

    interface Listener {
        val currentPath: Path
        val currentCollection: FileCollection?
        fun navigateTo(path: Path)
        fun navigateToRoot(path: Path)
        fun navigateToDefaultRoot()
        fun observeCurrentPath(owner: LifecycleOwner, observer: (Path) -> Unit)
        fun observeCurrentCollection(
            owner: LifecycleOwner,
            observer: (FileCollection?) -> Unit
        )
        fun showCollection(collection: FileCollection)
        fun closeNavigationDrawer()
    }
}
