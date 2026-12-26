package me.zhanghai.android.files.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import me.zhanghai.android.files.databinding.TileListFragmentBinding
import me.zhanghai.android.files.util.Failure
import me.zhanghai.android.files.util.Loading
import me.zhanghai.android.files.util.Stateful

/** A screen with an app bar and a [TileListAdapter]. */
abstract class TileListFragment : Fragment() {
    protected lateinit var binding: TileListFragmentBinding
        private set

    protected val adapter = TileListAdapter()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View =
        TileListFragmentBinding.inflate(inflater, container, false)
            .also { binding = it }
            .root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setHasOptionsMenu(true)
        val activity = requireActivity() as AppCompatActivity
        activity.setSupportActionBar(binding.toolbar)
        activity.supportActionBar!!.setDisplayHomeAsUpEnabled(true)
        binding.recyclerView.layoutManager = LinearLayoutManager(activity)
        binding.recyclerView.adapter = adapter
        binding.recyclerView.setOnApplyWindowInsetsListener(
            ScrollingViewOnApplyWindowInsetsListener(binding.recyclerView)
        )
    }

    /** Previous content is kept while it is being reloaded. */
    protected fun setItems(
        stateful: Stateful<*>,
        items: List<TileItem>,
        @StringRes emptyTextRes: Int
    ) {
        binding.progress.isVisible = stateful is Loading && items.isEmpty()
        binding.emptyView.isVisible = stateful !is Loading && items.isEmpty()
        if (stateful is Failure) {
            binding.emptyView.text = stateful.throwable.toString()
        } else {
            binding.emptyView.setText(emptyTextRes)
        }
        adapter.replace(items)
    }
}
