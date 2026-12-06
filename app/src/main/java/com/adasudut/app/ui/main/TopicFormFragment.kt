package com.adasudut.app.ui.main

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.adasudut.app.R
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.TopicPreset
import com.adasudut.app.databinding.FragmentTopicFormBinding
import com.adasudut.app.util.Resource
import com.adasudut.app.util.Validators
import com.adasudut.app.util.hideKeyboard
import com.adasudut.app.util.inputText
import com.adasudut.app.util.setErrorRes

/** Form topik: dipakai untuk membuat topik baru (tab Buat) dan mengedit topik (ada topicId). */
class TopicFormFragment : Fragment() {

    private var _binding: FragmentTopicFormBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TopicFormViewModel by viewModels()
    private val topicsViewModel: TopicsViewModel by activityViewModels()

    private val topicId: String?
        get() = arguments?.getString(ARG_TOPIC_ID)?.takeIf { it.isNotEmpty() }

    private val isEditMode: Boolean
        get() = topicId != null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTopicFormBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.layoutCreateOptions.isVisible = !isEditMode
        binding.tvFormTitle.setText(
            if (isEditMode) R.string.form_edit_title else R.string.form_create_title
        )
        binding.btnSave.setText(
            if (isEditMode) R.string.action_save_changes else R.string.action_create_topic
        )

        setupCategoryDropdown()
        binding.chipGroupPreset.setOnCheckedStateChangeListener { _, _ -> updatePresetInfo() }
        updatePresetInfo()

        binding.btnSave.setOnClickListener { submit() }
        binding.states.btnRetry.setOnClickListener { loadTopicIfEditing() }

        loadTopicIfEditing()
        viewModel.topic.observe(viewLifecycleOwner) { renderTopic(it) }
        viewModel.saveState.observe(viewLifecycleOwner) { renderSave(it) }
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        updatePresetInfo()
    }

    private fun loadTopicIfEditing() {
        topicId?.let { viewModel.loadTopic(it) }
    }

    private fun setupCategoryDropdown() {
        val categories = resources.getStringArray(R.array.categories)
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_list_item_1,
            categories
        )
        binding.actvCategory.setAdapter(adapter)
    }

    private fun selectedDurationHours(): Int = when (binding.chipGroupDuration.checkedChipId) {
        R.id.chipDuration1h -> 1
        R.id.chipDuration6h -> 6
        R.id.chipDuration3d -> 72
        R.id.chipDuration7d -> 168
        else -> 24
    }

    private fun selectedPreset(): TopicPreset = when (binding.chipGroupPreset.checkedChipId) {
        R.id.chipPresetSantai -> TopicPreset.SANTAI
        R.id.chipPresetArena -> TopicPreset.ARENA
        else -> TopicPreset.STANDAR
    }

    private fun updatePresetInfo() {
        val preset = selectedPreset()
        val participants = if (preset.batasPeserta == 0L) {
            getString(R.string.participants_unlimited)
        } else {
            getString(R.string.participants_limited, preset.batasPeserta)
        }
        binding.tvPresetInfo.text = getString(
            R.string.preset_info,
            participants,
            preset.batasArgumen,
            preset.batasSanggahan
        )
    }

    private fun submit() {
        val title = binding.tilTitle.inputText
        val description = binding.tilDescription.inputText
        val category = binding.actvCategory.text?.toString().orEmpty()

        val titleError = Validators.topicTitle(title)
        val descriptionError = Validators.topicDescription(description)
        val categoryError = Validators.category(category)
        binding.tilTitle.setErrorRes(titleError)
        binding.tilDescription.setErrorRes(descriptionError)
        binding.tilCategory.setErrorRes(categoryError)
        if (titleError != null || descriptionError != null || categoryError != null) return

        binding.root.hideKeyboard()
        val id = topicId
        if (id != null) {
            viewModel.update(id, title, description, category)
        } else {
            viewModel.create(title, description, category, selectedDurationHours(), selectedPreset())
        }
    }

    private fun renderTopic(state: Resource<Topic>?) {
        if (!isEditMode) return
        binding.states.progress.isVisible = state is Resource.Loading
        binding.states.layoutError.isVisible = state is Resource.Error
        binding.scroll.isVisible = state is Resource.Success

        when (state) {
            is Resource.Success -> fillForm(state.data)
            is Resource.Error -> binding.states.tvErrorMessage.setText(state.messageRes)
            else -> Unit
        }
    }

    private fun fillForm(topic: Topic) {
        // Isi hanya sekali, supaya hasil ketikan tidak tertimpa saat layar diputar
        if (viewModel.formFilled) return
        viewModel.formFilled = true

        binding.tilTitle.editText?.setText(topic.judul)
        binding.tilDescription.editText?.setText(topic.deskripsi)
        binding.actvCategory.setText(topic.kategori, false)
    }

    private fun renderSave(state: Resource<Unit>?) {
        val saving = state is Resource.Loading
        binding.progressSave.isVisible = saving
        binding.btnSave.isEnabled = !saving
        binding.tvSaveError.isVisible = state is Resource.Error

        when (state) {
            is Resource.Error -> binding.tvSaveError.setText(state.messageRes)
            is Resource.Success -> onSaved()
            else -> Unit
        }
    }

    private fun onSaved() {
        viewModel.saveHandled()
        topicsViewModel.refresh()

        if (isEditMode) {
            Toast.makeText(requireContext(), R.string.topic_updated, Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
        } else {
            Toast.makeText(requireContext(), R.string.topic_created, Toast.LENGTH_SHORT).show()
            // Kembali ke tab Hari Ini, tempat topik baru muncul
            val options = NavOptions.Builder()
                .setPopUpTo(R.id.todayFragment, false)
                .setLaunchSingleTop(true)
                .build()
            findNavController().navigate(R.id.todayFragment, null, options)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val ARG_TOPIC_ID = "topicId"
    }
}