package com.adasudut.app.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.adasudut.app.R
import com.adasudut.app.data.model.Participant
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.databinding.FragmentArgumentFormBinding
import com.adasudut.app.util.Resource
import com.adasudut.app.util.Validators
import com.adasudut.app.util.hideKeyboard
import com.adasudut.app.util.inputText
import com.adasudut.app.util.setErrorRes

class ArgumentFormFragment : Fragment() {

    private var _binding: FragmentArgumentFormBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ArgumentFormViewModel by viewModels()

    private val topicId: String
        get() = arguments?.getString("topicId").orEmpty()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArgumentFormBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSubmit.setOnClickListener { submit() }
        binding.states.btnRetry.setOnClickListener { viewModel.loadParticipation(topicId) }
        binding.chipGroupSide.setOnCheckedStateChangeListener { _, _ ->
            binding.tvSideError.isVisible = false
        }

        // Hanya saat layar pertama kali dibuka; setelah diputar, pilihan pengguna dipulihkan sistem
        if (savedInstanceState == null) preselectSide()

        viewModel.participation.observe(viewLifecycleOwner) { renderParticipation(it) }
        viewModel.postState.observe(viewLifecycleOwner) { renderPost(it) }
        viewModel.loadParticipation(topicId)
    }

    /** Sisi yang dipilih saat memberi suara langsung terpilih di form ini. */
    private fun preselectSide() {
        when (arguments?.getString("side")) {
            VoteSide.PRO.value -> binding.chipGroupSide.check(R.id.chipSidePro)
            VoteSide.KONTRA.value -> binding.chipGroupSide.check(R.id.chipSideKontra)
        }
    }

    private fun renderParticipation(state: Resource<Participant?>?) {
        binding.states.progress.isVisible = state is Resource.Loading
        binding.states.layoutError.isVisible = state is Resource.Error
        binding.scroll.isVisible = state is Resource.Success

        when (state) {
            is Resource.Success -> bindSide(state.data)
            is Resource.Error -> binding.states.tvErrorMessage.setText(state.messageRes)
            else -> Unit
        }
    }

    /** Pengguna yang sudah bergabung tidak bisa memilih sisi lagi. */
    private fun bindSide(participant: Participant?) {
        val joined = participant != null
        binding.tvSideLabel.isVisible = !joined
        binding.chipGroupSide.isVisible = !joined
        binding.tvSideHint.isVisible = !joined
        binding.tvSideFixed.isVisible = joined
        if (participant != null) {
            binding.tvSideFixed.text = getString(
                R.string.side_fixed,
                getString(participant.side.labelRes)
            )
        }
    }

    private fun submit() {
        val claim = binding.tilClaim.inputText
        val reason = binding.tilReason.inputText
        val source = binding.tilSource.inputText

        val participant = (viewModel.participation.value as? Resource.Success)?.data
        val side: VoteSide? = participant?.side ?: when (binding.chipGroupSide.checkedChipId) {
            R.id.chipSidePro -> VoteSide.PRO
            R.id.chipSideKontra -> VoteSide.KONTRA
            else -> null
        }

        val claimError = Validators.claim(claim)
        val reasonError = Validators.reason(reason)
        binding.tilClaim.setErrorRes(claimError)
        binding.tilReason.setErrorRes(reasonError)
        binding.tvSideError.isVisible = side == null
        if (claimError != null || reasonError != null || side == null) return

        binding.root.hideKeyboard()
        viewModel.post(topicId, side, claim, reason, source)
    }

    private fun renderPost(state: Resource<Unit>?) {
        val sending = state is Resource.Loading
        binding.progressSubmit.isVisible = sending
        binding.btnSubmit.isEnabled = !sending
        binding.tvSubmitError.isVisible = state is Resource.Error

        when (state) {
            is Resource.Error -> binding.tvSubmitError.setText(state.messageRes)
            is Resource.Success -> onPosted()
            else -> Unit
        }
    }

    private fun onPosted() {
        viewModel.postHandled()
        Toast.makeText(requireContext(), R.string.argument_sent, Toast.LENGTH_SHORT).show()
        findNavController().navigateUp()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}