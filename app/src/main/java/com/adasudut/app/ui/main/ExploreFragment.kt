package com.adasudut.app.ui.main

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.PopupMenu
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.adasudut.app.R
import com.adasudut.app.databinding.FragmentExploreBinding
import com.adasudut.app.util.Resource
import com.adasudut.app.util.hideKeyboard
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar

class ExploreFragment : Fragment() {

    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TopicsViewModel by activityViewModels()

    private val adapter = TopicAdapter { topic ->
        findNavController().navigate(R.id.topicDetailFragment, bundleOf("topicId" to topic.id))
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExploreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvTopics.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTopics.adapter = adapter
        binding.swipe.setOnRefreshListener { viewModel.refresh() }
        binding.states.btnRetry.setOnClickListener { viewModel.refresh() }

        setupSearch()
        setupCategoryChips()
        setupSortAndStatus()

        viewModel.explore.observe(viewLifecycleOwner) {
            adapter.submitList(it)
            render()
        }
        viewModel.state.observe(viewLifecycleOwner) { render() }
    }

    private fun setupSearch() {
        // Teks pencarian selalu diambil dari ViewModel, jadi tidak hilang saat layar diputar
        binding.etSearch.setText(viewModel.filter.query)
        binding.btnClearSearch.isVisible = viewModel.filter.query.isNotEmpty()

        binding.etSearch.doAfterTextChanged { text ->
            binding.btnClearSearch.isVisible = !text.isNullOrEmpty()
            viewModel.setQuery(text?.toString().orEmpty())
        }
        binding.btnClearSearch.setOnClickListener { binding.etSearch.text?.clear() }
        binding.etSearch.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                v.hideKeyboard()
                true
            } else {
                false
            }
        }
    }

    private fun setupCategoryChips() {
        addCategoryChip(getString(R.string.filter_all), null)
        resources.getStringArray(R.array.categories).forEach { addCategoryChip(it, it) }

        binding.chipGroupCategory.setOnCheckedStateChangeListener { group, checkedIds ->
            val chip = checkedIds.firstOrNull()?.let { group.findViewById<Chip>(it) }
            viewModel.setCategory(chip?.tag as? String)
        }
    }

    private fun addCategoryChip(label: String, category: String?) {
        val chip = layoutInflater.inflate(
            R.layout.item_filter_chip,
            binding.chipGroupCategory,
            false
        ) as Chip
        chip.id = View.generateViewId()
        chip.text = label
        chip.tag = category
        chip.isChecked = viewModel.filter.category == category
        binding.chipGroupCategory.addView(chip)
    }

    private fun setupSortAndStatus() {
        binding.tvSortNewest.setOnClickListener {
            viewModel.setSort(SortOrder.NEWEST)
            renderSortAndStatus()
        }
        binding.tvSortPopular.setOnClickListener {
            viewModel.setSort(SortOrder.POPULAR)
            renderSortAndStatus()
        }
        binding.tvStatus.setOnClickListener { showStatusMenu() }
        renderSortAndStatus()
    }

    private fun showStatusMenu() {
        PopupMenu(requireContext(), binding.tvStatus).apply {
            menu.add(Menu.NONE, 0, 0, R.string.filter_all)
            menu.add(Menu.NONE, 1, 1, R.string.filter_status_active)
            menu.add(Menu.NONE, 2, 2, R.string.filter_status_closed)
            setOnMenuItemClickListener { item ->
                viewModel.setStatus(
                    when (item.itemId) {
                        1 -> StatusFilter.ACTIVE
                        2 -> StatusFilter.CLOSED
                        else -> StatusFilter.ALL
                    }
                )
                renderSortAndStatus()
                true
            }
        }.show()
    }

    private fun renderSortAndStatus() {
        val popular = viewModel.filter.sort == SortOrder.POPULAR
        styleToggle(binding.tvSortNewest, !popular)
        styleToggle(binding.tvSortPopular, popular)

        val statusLabel = when (viewModel.filter.status) {
            StatusFilter.ALL -> getString(R.string.filter_all)
            StatusFilter.ACTIVE -> getString(R.string.filter_status_active)
            StatusFilter.CLOSED -> getString(R.string.filter_status_closed)
        }
        binding.tvStatus.text = getString(R.string.filter_status_label, statusLabel)
    }

    private fun styleToggle(view: TextView, selected: Boolean) {
        view.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        val colorAttr = if (selected) {
            com.google.android.material.R.attr.colorOnSurface
        } else {
            com.google.android.material.R.attr.colorOnSurfaceVariant
        }
        view.setTextColor(MaterialColors.getColor(view, colorAttr))
    }

    private fun render() {
        val state = viewModel.state.value
        val filtering = viewModel.filter.hasActiveFilter
        binding.states.tvEmptyTitle.setText(
            if (filtering) R.string.empty_no_match_title else R.string.empty_explore_title
        )
        binding.states.tvEmptyMessage.setText(
            if (filtering) R.string.empty_no_match_message else R.string.empty_explore_message
        )
        renderListState(
            binding.states,
            binding.swipe,
            state,
            viewModel.hasLoaded,
            viewModel.explore.value.isNullOrEmpty()
        )
        if (state is Resource.Error && viewModel.hasLoaded) {
            Snackbar.make(binding.root, state.messageRes, Snackbar.LENGTH_LONG).show()
            viewModel.errorShown()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}