package com.adasudut.app.ui.main

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.adasudut.app.R
import com.adasudut.app.data.model.Argument
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.TopicPreset
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.databinding.FragmentTopicDetailBinding
import com.adasudut.app.util.Resource
import com.adasudut.app.util.ShareCardRenderer
import com.adasudut.app.util.TimeFormat
import com.adasudut.app.util.displayHandle
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TopicDetailFragment : Fragment() {

    private var _binding: FragmentTopicDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TopicDetailViewModel by viewModels()
    private val topicsViewModel: TopicsViewModel by activityViewModels()

    private val argumentAdapter = ArgumentAdapter(
        onClick = { openArgument(it) },
        onRebut = { openArgument(it, focusRebuttal = true) }
    )

    private val topicId: String
        get() = arguments?.getString("topicId").orEmpty()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTopicDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvArguments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvArguments.adapter = argumentAdapter
        binding.rvArguments.isNestedScrollingEnabled = false
        binding.ratioBar.setOnDark(true)

        val goBack = View.OnClickListener { findNavController().navigateUp() }
        binding.btnBack.setOnClickListener(goBack)
        binding.btnBackState.setOnClickListener(goBack)
        binding.states.btnRetry.setOnClickListener { viewModel.load(topicId) }

        binding.btnVotePro.setOnClickListener { viewModel.vote(topicId, VoteSide.PRO) }
        binding.btnVoteKontra.setOnClickListener { viewModel.vote(topicId, VoteSide.KONTRA) }
        binding.tvTabPro.setOnClickListener { selectTab(VoteSide.PRO) }
        binding.tvTabKontra.setOnClickListener { selectTab(VoteSide.KONTRA) }
        binding.btnWriteArgument.setOnClickListener {
            // Sisi yang dipilih saat memberi suara langsung terpilih di form argumen
            val myVote = (viewModel.myVote.value as? Resource.Success)?.data
            findNavController().navigate(
                R.id.argumentFormFragment,
                bundleOf(
                    "topicId" to topicId,
                    "side" to myVote?.value.orEmpty()
                )
            )
        }
        binding.btnRetryArguments.setOnClickListener {
            viewModel.loadArguments(topicId)
            viewModel.loadParticipation(topicId)
        }

        viewModel.topic.observe(viewLifecycleOwner) { renderTopic(it) }
        viewModel.myVote.observe(viewLifecycleOwner) { renderVote() }
        viewModel.voteState.observe(viewLifecycleOwner) { renderVoteState(it) }
        viewModel.deleteState.observe(viewLifecycleOwner) { renderDelete(it) }
        viewModel.arguments.observe(viewLifecycleOwner) { renderArgumentList() }
        viewModel.participation.observe(viewLifecycleOwner) {
            renderPanel()
            renderArgumentList()
        }

        // Selalu muat ulang agar perubahan dari layar lain langsung terlihat
        viewModel.load(topicId)
        viewModel.loadMyVote(topicId)
        viewModel.loadArguments(topicId)
        viewModel.loadParticipation(topicId)
    }

    private fun openArgument(argument: Argument, focusRebuttal: Boolean = false) {
        findNavController().navigate(
            R.id.argumentDetailFragment,
            bundleOf(
                "topicId" to topicId,
                "argId" to argument.id,
                "focusRebuttal" to focusRebuttal
            )
        )
    }

    /**
     * Tombol Sanggah hanya tampil jika ruang aktif, pengguna sudah menulis argumen (bergabung),
     * argumen itu dari sisi lawan, dan jatah sanggahannya masih ada.
     */
    private fun canRebut(argument: Argument): Boolean {
        val topic = (viewModel.topic.value as? Resource.Success)?.data ?: return false
        val participant = (viewModel.participation.value as? Resource.Success)?.data ?: return false
        return topic.isOpen &&
            participant.side.value != argument.sisi &&
            participant.jumlahSanggahan < topic.batasSanggahan
    }

    private fun selectTab(side: VoteSide) {
        if (viewModel.selectedSide == side) return
        viewModel.selectedSide = side
        renderArgumentList()
    }

    // ---- Topik dan header ----

    private fun renderTopic(state: Resource<Topic>?) {
        val success = state is Resource.Success
        binding.states.progress.isVisible = state is Resource.Loading
        binding.states.layoutError.isVisible = state is Resource.Error
        binding.scroll.isVisible = success
        binding.panelBottom.isVisible = success
        binding.btnBackState.isVisible = !success

        when (state) {
            is Resource.Success -> bindTopic(state.data)
            is Resource.Error -> binding.states.tvErrorMessage.setText(state.messageRes)
            else -> Unit
        }
    }

    private fun bindTopic(topic: Topic) {
        val context = requireContext()
        val creator = if (topic.isOfficial) {
            getString(R.string.app_name)
        } else {
            displayHandle(topic.pembuatNama).ifBlank { getString(R.string.topic_creator_unknown) }
        }

        binding.tvSubtitle.text = getString(R.string.detail_subtitle, topic.kategori, creator)
        binding.tvOfficial.isVisible = topic.isOfficial
        binding.tvTitle.text = topic.judul

        binding.tvStatusPill.text = if (topic.isOpen) {
            getString(
                R.string.detail_status_open,
                TimeFormat.remaining(context, topic.tanggalTutup - System.currentTimeMillis())
            )
        } else {
            getString(R.string.topic_status_closed)
        }

        binding.ratioBar.setVotes(topic.jumlahPro, topic.jumlahKontra)
        val total = topic.totalVotes
        val proPercent = if (total == 0L) 0 else Math.round(topic.jumlahPro * 100f / total)
        binding.tvProStat.text = getString(R.string.stat_pro, topic.jumlahPro, proPercent)
        binding.tvKontraStat.text = getString(R.string.stat_kontra, topic.jumlahKontra)
        binding.tvSeats.text = if (topic.batasPeserta == 0L) {
            getString(R.string.seats_unlimited, topic.jumlahPeserta)
        } else {
            getString(R.string.seats_limited, topic.jumlahPeserta, topic.batasPeserta)
        }

        binding.tvDescription.text = topic.deskripsi
        binding.tvDescription.isVisible = topic.deskripsi.isNotBlank()

        val preset = TopicPreset.fromName(topic.preset)
        val participants = if (topic.batasPeserta == 0L) {
            getString(R.string.participants_unlimited)
        } else {
            getString(R.string.participants_limited, topic.batasPeserta)
        }
        binding.tvRules.text = getString(
            R.string.rules_line,
            getString(preset.labelRes),
            getString(
                R.string.preset_info,
                participants,
                topic.batasArgumen,
                topic.batasSanggahan
            )
        )

        binding.btnShare.setOnClickListener { shareTopic(topic) }

        // Edit dan Hapus hanya untuk pemilik topik (topik resmi tidak punya pemilik)
        val isOwner = !topic.isOfficial && topic.pembuatId == viewModel.currentUid
        binding.btnMore.isVisible = isOwner
        binding.btnMore.setOnClickListener { showOwnerMenu(topic) }

        renderVote()
        renderPanel()
        renderArgumentList()
    }

    // ---- Bagikan topik ----

    /**
     * Membuat kartu gambar topik di latar belakang, lalu membagikannya bersama teks keterangan
     * lewat Intent.ACTION_SEND (WhatsApp, Story Instagram, dan aplikasi lain).
     */
    private fun shareTopic(topic: Topic) {
        val appContext = requireContext().applicationContext
        binding.btnShare.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            val file: File? = try {
                withContext(Dispatchers.Default) {
                    val bitmap = ShareCardRenderer.render(appContext, topic)
                    ShareCardRenderer.saveToCache(appContext, bitmap)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }

            // Layar mungkin sudah ditutup saat gambar selesai dibuat
            val currentBinding = _binding ?: return@launch
            currentBinding.btnShare.isEnabled = true

            if (file == null) {
                Toast.makeText(requireContext(), R.string.share_failed, Toast.LENGTH_SHORT).show()
            } else {
                startShareChooser(topic, file)
            }
        }
    }

    private fun startShareChooser(topic: Topic, file: File) {
        val context = requireContext()
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: IllegalArgumentException) {
            Toast.makeText(context, R.string.share_failed, Toast.LENGTH_SHORT).show()
            return
        }

        val lines = mutableListOf(
            getString(R.string.share_intro),
            topic.judul,
            getString(R.string.share_votes, topic.jumlahPro, topic.jumlahKontra)
        )
        val link = getString(R.string.share_app_link)
        if (link.isNotBlank()) lines.add(getString(R.string.share_download_prefix, link))

        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, topic.judul)
            putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n\n"))
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_chooser_title)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.share_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showOwnerMenu(topic: Topic) {
        PopupMenu(requireContext(), binding.btnMore).apply {
            menu.add(Menu.NONE, MENU_EDIT, 0, R.string.action_edit)
            menu.add(Menu.NONE, MENU_DELETE, 1, R.string.action_delete)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_EDIT -> findNavController().navigate(
                        R.id.editTopicFragment,
                        bundleOf("topicId" to topic.id)
                    )
                    MENU_DELETE -> showDeleteDialog(topic)
                }
                true
            }
        }.show()
    }

    // ---- Suara ----

    private fun renderVote() {
        val topic = (viewModel.topic.value as? Resource.Success)?.data ?: return
        val open = topic.isOpen
        val saving = viewModel.voteState.value is Resource.Loading
        val myVoteState = viewModel.myVote.value
        val myVote = (myVoteState as? Resource.Success)?.data

        binding.btnVotePro.isEnabled = open && !saving
        binding.btnVoteKontra.isEnabled = open && !saving
        binding.progressVote.isVisible = saving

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

        val voteText = when (myVoteState) {
            is Resource.Success -> when (myVoteState.data) {
                VoteSide.PRO -> getString(R.string.vote_current_pro)
                VoteSide.KONTRA -> getString(R.string.vote_current_kontra)
                null -> getString(R.string.vote_none)
            }
            is Resource.Error -> getString(R.string.vote_load_failed)
            else -> ""
        }
        binding.tvMyVote.text = if (open) {
            voteText
        } else {
            listOf(voteText, getString(R.string.vote_closed))
                .filter { it.isNotEmpty() }
                .joinToString("\n")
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
            is Resource.Success -> onVoted()
            else -> Unit
        }
        renderVote()
    }

    private fun onVoted() {
        viewModel.voteHandled()
        topicsViewModel.refresh()
        viewModel.load(topicId)
        Toast.makeText(requireContext(), R.string.vote_saved, Toast.LENGTH_SHORT).show()
    }

    // ---- Argumen ----

    private fun renderArgumentList() {
        val state = viewModel.arguments.value
        val side = viewModel.selectedSide

        val all = (state as? Resource.Success)?.data.orEmpty()
        val proCount = all.count { it.argument.sisi == VoteSide.PRO.value }
        val kontraCount = all.count { it.argument.sisi == VoteSide.KONTRA.value }
        binding.tvTabPro.text = getString(R.string.tab_pro, proCount)
        binding.tvTabKontra.text = getString(R.string.tab_kontra, kontraCount)
        styleTab(binding.tvTabPro, side == VoteSide.PRO, R.drawable.bg_tab_pro)
        styleTab(binding.tvTabKontra, side == VoteSide.KONTRA, R.drawable.bg_tab_kontra)

        binding.tvArgumentsMessage.isVisible =
            state is Resource.Loading || state is Resource.Error
        when (state) {
            is Resource.Loading -> binding.tvArgumentsMessage.setText(R.string.argument_loading)
            is Resource.Error -> binding.tvArgumentsMessage.setText(state.messageRes)
            else -> Unit
        }

        val shown = all
            .filter { it.argument.sisi == side.value }
            .map { it.copy(canRebut = canRebut(it.argument)) }
        argumentAdapter.submitList(shown)
        binding.tvArgumentsEmpty.isVisible = state is Resource.Success && shown.isEmpty()

        updateRetryVisibility()
    }

    private fun styleTab(tab: TextView, selected: Boolean, @DrawableRes selectedBackground: Int) {
        if (selected) {
            tab.setBackgroundResource(selectedBackground)
            tab.setTextColor(
                MaterialColors.getColor(tab, com.google.android.material.R.attr.colorSurface)
            )
        } else {
            tab.background = null
            tab.setTextColor(
                MaterialColors.getColor(tab, com.google.android.material.R.attr.colorOnSurfaceVariant)
            )
        }
        tab.setTypeface(null, android.graphics.Typeface.BOLD)
    }

    /** Panel bawah: sisi debat, sisa jatah, dan tombol Tulis argumen. */
    private fun renderPanel() {
        val topic = (viewModel.topic.value as? Resource.Success)?.data ?: return
        val participationState = viewModel.participation.value
        val participant = (participationState as? Resource.Success)?.data

        val statusText = when {
            participationState !is Resource.Success -> ""
            participant == null -> getString(R.string.my_status_not_joined)
            else -> getString(
                R.string.panel_status_joined,
                getString(participant.side.labelRes),
                (topic.batasArgumen - participant.jumlahArgumen).coerceAtLeast(0L),
                topic.batasArgumen,
                (topic.batasSanggahan - participant.jumlahSanggahan).coerceAtLeast(0L),
                topic.batasSanggahan
            )
        }
        binding.tvMyStatus.text = statusText
        binding.tvMyStatus.isVisible = statusText.isNotEmpty()

        // Alasan tombol dinonaktifkan (null = boleh menulis)
        val hintRes: Int? = when {
            !topic.isOpen -> R.string.argument_hint_closed
            participationState is Resource.Error -> participationState.messageRes
            participationState is Resource.Success && participant == null && topic.isFull ->
                R.string.argument_hint_full
            participant != null && participant.jumlahArgumen >= topic.batasArgumen ->
                R.string.argument_hint_limit
            else -> null
        }
        binding.btnWriteArgument.isEnabled =
            topic.isOpen && participationState is Resource.Success && hintRes == null
        binding.tvWriteHint.isVisible = hintRes != null
        if (hintRes != null) binding.tvWriteHint.setText(hintRes)

        updateRetryVisibility()
    }

    private fun updateRetryVisibility() {
        binding.btnRetryArguments.isVisible =
            viewModel.arguments.value is Resource.Error ||
                viewModel.participation.value is Resource.Error
    }

    // ---- Hapus topik ----

    private fun showDeleteDialog(topic: Topic) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_title)
            .setMessage(getString(R.string.delete_message, topic.judul))
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete(topic.id) }
            .show()
    }

    private fun renderDelete(state: Resource<Unit>?) {
        val deleting = state is Resource.Loading
        binding.progressDelete.isVisible = deleting
        binding.btnMore.isEnabled = !deleting
        binding.tvDeleteError.isVisible = state is Resource.Error

        when (state) {
            is Resource.Error -> binding.tvDeleteError.setText(state.messageRes)
            is Resource.Success -> onDeleted()
            else -> Unit
        }
    }

    private fun onDeleted() {
        viewModel.deleteHandled()
        topicsViewModel.refresh()
        Toast.makeText(requireContext(), R.string.topic_deleted, Toast.LENGTH_SHORT).show()
        findNavController().navigateUp()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val MENU_EDIT = 1
        const val MENU_DELETE = 2
    }
}