package com.adasudut.app.ui.main

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.adasudut.app.R
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.databinding.FragmentTodayBinding
import com.adasudut.app.util.Resource
import com.adasudut.app.util.TimeFormat
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar

class TodayFragment : Fragment() {

    private var _binding: FragmentTodayBinding? = null
    private val binding get() = _binding!!

    private val topicsViewModel: TopicsViewModel by activityViewModels()
    private val voteViewModel: DailyVoteViewModel by viewModels()

    private val trendingAdapter = TrendingAdapter { openTopic(it.id) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTodayBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Kembali dari layar detail: suara bisa sudah berubah di sana
        voteViewModel.invalidate()

        bindGreeting()

        binding.rvTrending.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTrending.adapter = trendingAdapter
        binding.rvTrending.isNestedScrollingEnabled = false

        binding.swipe.setOnRefreshListener { topicsViewModel.refresh() }
        binding.states.btnRetry.setOnClickListener { topicsViewModel.refresh() }
        binding.states.tvEmptyTitle.setText(R.string.empty_today_title)
        binding.states.tvEmptyMessage.setText(R.string.empty_today_message)

        binding.btnBell.setOnClickListener { findNavController().goToTab(R.id.profileFragment) }
        binding.btnSeeAll.setOnClickListener { openExplore(ExploreFilter()) }
        binding.quickAceh.setOnClickListener { openExplore(ExploreFilter(category = ACEH)) }
        binding.quickNewest.setOnClickListener { openExplore(ExploreFilter()) }
        binding.quickPopular.setOnClickListener {
            openExplore(ExploreFilter(sort = SortOrder.POPULAR))
        }
        binding.quickClosed.setOnClickListener {
            openExplore(ExploreFilter(status = StatusFilter.CLOSED))
        }

        binding.btnVotePro.setOnClickListener { vote(VoteSide.PRO) }
        binding.btnVoteKontra.setOnClickListener { vote(VoteSide.KONTRA) }

        topicsViewModel.today.observe(viewLifecycleOwner) { render() }
        topicsViewModel.state.observe(viewLifecycleOwner) { render() }
        topicsViewModel.trending.observe(viewLifecycleOwner) {
            trendingAdapter.submit(it)
            binding.layoutTrending.isVisible = it.isNotEmpty()
        }
        voteViewModel.myVote.observe(viewLifecycleOwner) { renderTodayTopic() }
        voteViewModel.voteState.observe(viewLifecycleOwner) { renderVoteState(it) }
    }

    private fun bindGreeting() {
        val first = topicsViewModel.displayName.trim().substringBefore(' ')
            .ifBlank { getString(R.string.greeting_fallback_name) }
        binding.tvGreeting.text = getString(R.string.greeting_hello, first)
        binding.tvAvatar.text = first.take(1).uppercase()
    }

    private fun currentTodayTopic(): Topic? =
        topicsViewModel.today.value?.firstOrNull { it.isOfficial }

    private fun openTopic(id: String) {
        findNavController().navigate(R.id.topicDetailFragment, bundleOf("topicId" to id))
    }

    private fun openExplore(filter: ExploreFilter) {
        topicsViewModel.setFilter(filter)
        findNavController().goToTab(R.id.exploreFragment)
    }

    private fun vote(side: VoteSide) {
        val topic = currentTodayTopic() ?: return
        voteViewModel.vote(topic.id, side)
    }

    private fun render() {
        val state = topicsViewModel.state.value
        val empty = topicsViewModel.today.value.isNullOrEmpty()

        renderListState(
            binding.states,
            binding.swipe,
            state,
            topicsViewModel.hasLoaded,
            empty
        )
        binding.layoutBody.isVisible = topicsViewModel.hasLoaded && !empty

        // Gagal memuat ulang padahal data lama masih ada: tampilkan pesan singkat
        if (state is Resource.Error && topicsViewModel.hasLoaded) {
            Snackbar.make(binding.root, state.messageRes, Snackbar.LENGTH_LONG).show()
            topicsViewModel.errorShown()
        }

        renderTodayTopic()
    }

    /** Menggambar kartu hitung mundur dan kartu Topik Hari Ini. */
    private fun renderTodayTopic() {
        val topic = currentTodayTopic()
        if (topic != null) voteViewModel.loadMyVote(topic.id)
        val myVote = (voteViewModel.myVote.value as? Resource.Success)?.data

        bindHero(topic, myVote)
        binding.cardToday.isVisible = topic != null
        if (topic != null) bindTodayCard(topic, myVote)
    }

    private fun bindHero(topic: Topic?, myVote: VoteSide?) {
        if (topic == null) {
            binding.heroRing.setProgressCompat(0, false)
            binding.tvHeroTitle.setText(R.string.hero_no_topic_title)
            binding.tvHeroSubtitle.setText(R.string.hero_no_topic_subtitle)
            binding.btnHero.setText(R.string.hero_button_explore)
            binding.btnHero.setOnClickListener { openExplore(ExploreFilter()) }
            return
        }

        if (topic.isOpen) {
            val remaining = topic.tanggalTutup - System.currentTimeMillis()
            val percent = (remaining * 100 / DAY_MILLIS).toInt().coerceIn(0, 100)
            binding.heroRing.setProgressCompat(percent, false)
            binding.tvHeroTitle.text = getString(
                R.string.hero_closing_title,
                TimeFormat.remaining(requireContext(), remaining)
            )
            binding.tvHeroSubtitle.setText(
                if (myVote != null) R.string.hero_subtitle_voted else R.string.hero_subtitle_not_voted
            )
            binding.btnHero.setText(R.string.hero_button_continue)
        } else {
            binding.heroRing.setProgressCompat(0, false)
            binding.tvHeroTitle.setText(R.string.hero_closed_title)
            binding.tvHeroSubtitle.setText(R.string.hero_subtitle_closed)
            binding.btnHero.setText(R.string.hero_button_results)
        }
        binding.btnHero.setOnClickListener { openTopic(topic.id) }
    }

    private fun bindTodayCard(topic: Topic, myVote: VoteSide?) {
        binding.tvTodayCategory.text = topic.kategori
        binding.tvTodayTitle.text = topic.judul
        binding.tvTodayTitle.setOnClickListener { openTopic(topic.id) }
        binding.ratioBar.setVotes(topic.jumlahPro, topic.jumlahKontra)

        val total = topic.totalVotes
        val proPercent = if (total == 0L) 0 else Math.round(topic.jumlahPro * 100f / total)
        val kontraPercent = if (total == 0L) 0 else 100 - proPercent
        binding.tvProPct.text = getString(R.string.percent_pro, proPercent)
        binding.tvKontraPct.text = getString(R.string.percent_kontra, kontraPercent)

        binding.tvVotesInfo.text = when {
            total == 0L -> getString(R.string.today_no_votes)
            topic.isOpen -> getString(
                R.string.today_votes_open,
                total,
                TimeFormat.remaining(
                    requireContext(),
                    topic.tanggalTutup - System.currentTimeMillis()
                )
            )
            else -> getString(R.string.today_votes_closed, total)
        }

        val saving = voteViewModel.voteState.value is Resource.Loading
        val enabled = topic.isOpen && !saving
        binding.btnVotePro.isEnabled = enabled
        binding.btnVoteKontra.isEnabled = enabled

        when (myVote) {
            VoteSide.PRO -> {
                styleSideButton(binding.btnVotePro, R.color.topic_pro, true, R.string.vote_selected_pro)
                styleSideButton(binding.btnVoteKontra, R.color.topic_kontra, false, R.string.vote_switch_kontra)
            }
            VoteSide.KONTRA -> {
                styleSideButton(binding.btnVotePro, R.color.topic_pro, false, R.string.vote_switch_pro)
                styleSideButton(binding.btnVoteKontra, R.color.topic_kontra, true, R.string.vote_selected_kontra)
            }
            null -> {
                styleSideButton(binding.btnVotePro, R.color.topic_pro, true, R.string.vote_choose_pro)
                styleSideButton(binding.btnVoteKontra, R.color.topic_kontra, true, R.string.vote_choose_kontra)
            }
        }
    }

    private fun styleSideButton(
        button: MaterialButton,
        @ColorRes colorRes: Int,
        filled: Boolean,
        @StringRes textRes: Int
    ) {
        val color = ContextCompat.getColor(requireContext(), colorRes)
        val onFilled = MaterialColors.getColor(
            button,
            com.google.android.material.R.attr.colorSurface
        )
        button.setText(textRes)
        button.strokeColor = ColorStateList.valueOf(color)
        button.strokeWidth = if (filled) 0 else (2 * resources.displayMetrics.density).toInt()
        button.backgroundTintList = ColorStateList.valueOf(if (filled) color else Color.TRANSPARENT)
        button.setTextColor(if (filled) onFilled else color)
        button.alpha = if (button.isEnabled) 1f else 0.5f
    }

    private fun renderVoteState(state: Resource<VoteSide>?) {
        binding.tvVoteError.isVisible = state is Resource.Error
        when (state) {
            is Resource.Error -> binding.tvVoteError.setText(state.messageRes)
            is Resource.Success -> {
                voteViewModel.voteHandled()
                topicsViewModel.refresh()
                Toast.makeText(requireContext(), R.string.vote_saved, Toast.LENGTH_SHORT).show()
            }
            else -> Unit
        }
        renderTodayTopic()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val ACEH = "Aceh"
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}