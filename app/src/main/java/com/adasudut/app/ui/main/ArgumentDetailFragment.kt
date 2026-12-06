package com.adasudut.app.ui.main

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.adasudut.app.R
import com.adasudut.app.data.model.Argument
import com.adasudut.app.data.model.Rebuttal
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.databinding.FragmentArgumentDetailBinding
import com.adasudut.app.util.Resource
import com.adasudut.app.util.Validators
import com.adasudut.app.util.hideKeyboard
import com.adasudut.app.util.inputText
import com.adasudut.app.util.setErrorRes
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout

class ArgumentDetailFragment : Fragment() {

    private var _binding: FragmentArgumentDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ArgumentDetailViewModel by viewModels()
    private val rebuttalAdapter = RebuttalAdapter(
        onReply = { showReplyDialog(it) },
        onReport = { showReportDialog(it.id) }
    )

    // Dibuka lewat tombol Sanggah di kartu: gulir ke form sanggahan sekali saja
    private var focusHandled = false

    private val topicId: String
        get() = arguments?.getString("topicId").orEmpty()

    private val argId: String
        get() = arguments?.getString("argId").orEmpty()

    private val focusRebuttal: Boolean
        get() = arguments?.getBoolean("focusRebuttal", false) == true

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArgumentDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        focusHandled = savedInstanceState != null
        binding.rvRebuttals.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRebuttals.adapter = rebuttalAdapter
        binding.rvRebuttals.isNestedScrollingEnabled = false

        binding.states.btnRetry.setOnClickListener { viewModel.load(topicId, argId) }
        binding.btnRetryExtras.setOnClickListener { viewModel.load(topicId, argId) }
        binding.btnConvince.setOnClickListener { viewModel.toggleConvincing(topicId, argId) }
        binding.btnSendRebuttal.setOnClickListener { submitRebuttal() }

        viewModel.core.observe(viewLifecycleOwner) { render() }
        viewModel.rebuttals.observe(viewLifecycleOwner) { render() }
        viewModel.convinced.observe(viewLifecycleOwner) { render() }
        viewModel.participation.observe(viewLifecycleOwner) { render() }
        viewModel.convinceState.observe(viewLifecycleOwner) { render() }
        viewModel.rebuttalState.observe(viewLifecycleOwner) {
            renderRebuttalState(it)
            render()
        }
        viewModel.replies.observe(viewLifecycleOwner) { render() }
        viewModel.replyState.observe(viewLifecycleOwner) { state ->
            handleAction(state, R.string.reply_sent) { viewModel.replyHandled() }
        }
        viewModel.editState.observe(viewLifecycleOwner) { state ->
            handleAction(state, R.string.argument_edited) { viewModel.editHandled() }
        }
        viewModel.reportState.observe(viewLifecycleOwner) { state ->
            handleAction(state, R.string.report_sent) { viewModel.reportHandled() }
        }
        viewModel.deleteState.observe(viewLifecycleOwner) { state ->
            handleAction(state, R.string.argument_deleted) {
                viewModel.deleteHandled()
                findNavController().navigateUp()
            }
        }

        viewModel.load(topicId, argId)
    }

    /** Menggambar ulang seluruh layar dari data terbaru di ViewModel. */
    private fun render() {
        val core = viewModel.core.value
        binding.states.progress.isVisible = core is Resource.Loading
        binding.states.layoutError.isVisible = core is Resource.Error
        binding.scroll.isVisible = core is Resource.Success
        if (core is Resource.Error) binding.states.tvErrorMessage.setText(core.messageRes)
        if (core !is Resource.Success) return

        val argument = core.data.argument
        val topic = core.data.topic
        bindArgument(argument)
        bindMenu(argument, topic)
        bindConvincing(argument, topic)
        bindRebuttals(argument, topic)
    }

    private fun bindArgument(argument: Argument) {
        val side = VoteSide.fromValue(argument.sisi)
        val colorRes = if (side == VoteSide.KONTRA) R.color.topic_kontra else R.color.topic_pro
        binding.tvSide.text = side?.let { getString(it.labelRes) }.orEmpty()
        binding.tvSide.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
        binding.tvClaim.text = argument.klaim
        binding.tvReason.text = argument.alasan
        binding.tvSource.isVisible = argument.sumber.isNotBlank()
        binding.tvSource.text = getString(R.string.argument_source, argument.sumber)
        val author = argument.penulisNama.ifBlank { getString(R.string.topic_creator_unknown) }
        binding.tvAuthor.text = getString(R.string.argument_author, author)
    }

    /** Titik tiga: Ubah/Hapus untuk penulis (selama ruang aktif), Laporkan untuk pembaca lain. */
    private fun bindMenu(argument: Argument, topic: Topic) {
        val own = argument.penulisId == viewModel.currentUid
        val canManage = own && topic.isOpen
        binding.btnMore.isVisible = canManage || !own
        binding.btnMore.setOnClickListener {
            PopupMenu(requireContext(), binding.btnMore).apply {
                if (canManage) {
                    menu.add(Menu.NONE, MENU_EDIT, 0, R.string.action_edit)
                    menu.add(Menu.NONE, MENU_DELETE, 1, R.string.action_delete)
                } else {
                    menu.add(Menu.NONE, MENU_REPORT, 0, R.string.action_report)
                }
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        MENU_EDIT -> showEditDialog(argument)
                        MENU_DELETE -> showDeleteDialog()
                        MENU_REPORT -> showReportDialog(null)
                    }
                    true
                }
            }.show()
        }
    }

    private fun bindConvincing(argument: Argument, topic: Topic) {
        val convincedState = viewModel.convinced.value
        val convinced = (convincedState as? Resource.Success)?.data == true
        val convinceState = viewModel.convinceState.value
        val acting = convinceState is Resource.Loading
        val own = argument.penulisId == viewModel.currentUid
        val open = topic.isOpen

        binding.btnConvince.text = getString(R.string.convince_button, argument.jumlahMeyakinkan)
        binding.btnConvince.isEnabled =
            open && !own && convincedState is Resource.Success && !acting
        styleToggleButton(binding.btnConvince, convinced)
        binding.progressConvince.isVisible = acting

        val hintRes: Int? = when {
            own -> R.string.convince_hint_own
            !open -> R.string.convince_hint_closed
            convincedState is Resource.Error -> convincedState.messageRes
            convinced -> R.string.convince_hint_done
            else -> null
        }
        binding.tvConvinceHint.isVisible = hintRes != null
        if (hintRes != null) binding.tvConvinceHint.setText(hintRes)

        binding.tvConvinceError.isVisible = convinceState is Resource.Error
        if (convinceState is Resource.Error) binding.tvConvinceError.setText(convinceState.messageRes)
    }

    private fun bindRebuttals(argument: Argument, topic: Topic) {
        val rebuttalsState = viewModel.rebuttals.value
        val uid = viewModel.currentUid
        val repliesByRebuttal = viewModel.replies.value.orEmpty()
        rebuttalAdapter.submitList(
            (rebuttalsState as? Resource.Success)?.data.orEmpty().map { rebuttal ->
                RebuttalUi(
                    rebuttal = rebuttal,
                    replies = repliesByRebuttal[rebuttal.id].orEmpty(),
                    // Hanya penulis argumen dan penulis sanggahan itu yang boleh saling membalas
                    canReply = topic.isOpen && uid != null &&
                        (uid == argument.penulisId || uid == rebuttal.penulisId),
                    canReport = uid != null && rebuttal.penulisId != uid
                )
            }
        )

        val messageRes: Int? = when (rebuttalsState) {
            is Resource.Loading -> R.string.rebuttal_loading
            is Resource.Error -> rebuttalsState.messageRes
            is Resource.Success -> if (rebuttalsState.data.isEmpty()) R.string.rebuttal_empty else null
            null -> null
        }
        binding.tvRebuttalMessage.isVisible = messageRes != null
        if (messageRes != null) binding.tvRebuttalMessage.setText(messageRes)

        val participationState = viewModel.participation.value
        binding.btnRetryExtras.isVisible =
            rebuttalsState is Resource.Error || participationState is Resource.Error

        val participant = (participationState as? Resource.Success)?.data
        val argumentSide = VoteSide.fromValue(argument.sisi)

        // Alasan form sanggahan tidak ditampilkan (null = boleh menulis, atau data masih dimuat)
        val hintRes: Int? = when {
            !topic.isOpen -> R.string.rebuttal_hint_closed
            participationState is Resource.Error -> participationState.messageRes
            participationState !is Resource.Success -> null
            participant == null -> R.string.rebuttal_hint_not_joined
            participant.side == argumentSide -> R.string.rebuttal_hint_same_side
            participant.jumlahSanggahan >= topic.batasSanggahan -> R.string.rebuttal_hint_limit
            else -> null
        }
        val canWrite = topic.isOpen &&
            participationState is Resource.Success &&
            participant != null &&
            hintRes == null

        binding.tvRebuttalQuota.isVisible = participant != null
        if (participant != null) {
            binding.tvRebuttalQuota.text = getString(
                R.string.rebuttal_quota,
                (topic.batasSanggahan - participant.jumlahSanggahan).coerceAtLeast(0L),
                topic.batasSanggahan
            )
        }

        binding.tvRebuttalHint.isVisible = hintRes != null
        if (hintRes != null) binding.tvRebuttalHint.setText(hintRes)

        val sending = viewModel.rebuttalState.value is Resource.Loading
        binding.layoutRebuttalForm.isVisible = canWrite
        binding.btnSendRebuttal.isEnabled = !sending
        binding.progressRebuttal.isVisible = sending

        // Datang dari tombol Sanggah di kartu: langsung gulir ke form dan fokus ke kolom tulis
        if (focusRebuttal && !focusHandled && canWrite) {
            focusHandled = true
            binding.scroll.post {
                val current = _binding ?: return@post
                current.scroll.smoothScrollTo(0, current.layoutRebuttalForm.top)
                current.etRebuttal.requestFocus()
            }
        }
    }

    // ---- Balas, ubah, hapus, laporkan ----

    /** Menangani hasil aksi sekali jalan: tampilkan pesan, lalu tandai sudah ditangani. */
    private fun handleAction(
        state: Resource<Unit>?,
        @StringRes successMessage: Int,
        onSuccess: () -> Unit
    ) {
        when (state) {
            is Resource.Success -> {
                Toast.makeText(requireContext(), successMessage, Toast.LENGTH_SHORT).show()
                onSuccess()
            }
            is Resource.Error -> {
                Toast.makeText(requireContext(), state.messageRes, Toast.LENGTH_LONG).show()
                // Hasil error yang sama tidak boleh muncul dua kali
                viewModel.replyHandled()
                viewModel.editHandled()
                viewModel.reportHandled()
                viewModel.deleteHandled()
            }
            else -> Unit
        }
    }

    private fun showReplyDialog(rebuttal: Rebuttal) {
        val content = layoutInflater.inflate(R.layout.dialog_text_input, null)
        val til = content.findViewById<TextInputLayout>(R.id.tilDialogInput)
        til.hint = getString(R.string.hint_reply)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.reply_title)
            .setView(content)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_send_reply, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val text = til.inputText
                val error = Validators.reply(text)
                til.setErrorRes(error)
                if (error == null) {
                    viewModel.postReply(topicId, argId, rebuttal.id, text)
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun showEditDialog(argument: Argument) {
        val content = layoutInflater.inflate(R.layout.dialog_edit_argument, null)
        val tilClaim = content.findViewById<TextInputLayout>(R.id.tilEditClaim)
        val tilReason = content.findViewById<TextInputLayout>(R.id.tilEditReason)
        val tilSource = content.findViewById<TextInputLayout>(R.id.tilEditSource)
        tilClaim.editText?.setText(argument.klaim)
        tilReason.editText?.setText(argument.alasan)
        tilSource.editText?.setText(argument.sumber)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.edit_argument_title)
            .setView(content)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val claimError = Validators.claim(tilClaim.inputText)
                val reasonError = Validators.reason(tilReason.inputText)
                tilClaim.setErrorRes(claimError)
                tilReason.setErrorRes(reasonError)
                if (claimError == null && reasonError == null) {
                    viewModel.editArgument(
                        topicId,
                        argId,
                        tilClaim.inputText,
                        tilReason.inputText,
                        tilSource.inputText
                    )
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun showDeleteDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_argument_title)
            .setMessage(R.string.delete_argument_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ ->
                viewModel.deleteArgument(topicId, argId)
            }
            .show()
    }

    /** Melaporkan argumen ini (rebuttalId null) atau satu sanggahan di dalamnya. */
    private fun showReportDialog(rebuttalId: String?) {
        val reasons = resources.getStringArray(R.array.report_reasons)
        var selected = -1
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.report_title)
            .setSingleChoiceItems(reasons, -1) { d, which ->
                selected = which
                (d as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
            }
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_report) { _, _ ->
                if (selected >= 0) viewModel.report(topicId, argId, rebuttalId, reasons[selected])
            }
            .create()
        // Tombol Laporkan baru aktif setelah alasan dipilih
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
        }
        dialog.show()
    }

    private fun styleToggleButton(button: MaterialButton, selected: Boolean) {
        val primary = MaterialColors.getColor(
            button,
            com.google.android.material.R.attr.colorPrimary
        )
        val surface = MaterialColors.getColor(
            button,
            com.google.android.material.R.attr.colorSurface
        )
        button.strokeColor = ColorStateList.valueOf(primary)
        if (selected) {
            button.backgroundTintList = ColorStateList.valueOf(primary)
            button.setTextColor(surface)
        } else {
            button.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            button.setTextColor(primary)
        }
        button.alpha = if (button.isEnabled) 1f else 0.5f
    }

    private fun submitRebuttal() {
        val text = binding.tilRebuttal.inputText
        val error = Validators.rebuttal(text)
        binding.tilRebuttal.setErrorRes(error)
        if (error != null) return

        binding.root.hideKeyboard()
        viewModel.postRebuttal(topicId, argId, text)
    }

    private fun renderRebuttalState(state: Resource<Unit>?) {
        binding.tvRebuttalError.isVisible = state is Resource.Error
        when (state) {
            is Resource.Error -> binding.tvRebuttalError.setText(state.messageRes)
            is Resource.Success -> onRebuttalSent()
            else -> Unit
        }
    }

    private fun onRebuttalSent() {
        viewModel.rebuttalHandled()
        binding.tilRebuttal.editText?.text?.clear()
        binding.tilRebuttal.error = null
        Toast.makeText(requireContext(), R.string.rebuttal_sent, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val MENU_EDIT = 1
        const val MENU_DELETE = 2
        const val MENU_REPORT = 3
    }
}