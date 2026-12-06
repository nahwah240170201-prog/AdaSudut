package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.R
import com.adasudut.app.data.model.Participant
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.data.repository.ArgumentRepository
import com.adasudut.app.data.repository.DebateRepository
import com.adasudut.app.data.repository.TopicRepository
import com.adasudut.app.data.repository.VoteRepository
import com.adasudut.app.util.Resource
import kotlinx.coroutines.launch

class TopicDetailViewModel : ViewModel() {

    private val repository = TopicRepository()
    private val voteRepository = VoteRepository()
    private val argumentRepository = ArgumentRepository()
    private val debateRepository = DebateRepository()

    val currentUid: String?
        get() = repository.currentUid

    /** Tab argumen yang sedang dibuka. Disimpan di sini agar tidak berganti saat layar diputar. */
    var selectedSide: VoteSide = VoteSide.PRO

    private var hasLoaded = false
    private var loading = false

    private var argumentsLoaded = false
    private var argumentsLoading = false

    private var participationLoaded = false
    private var participationLoading = false

    private val _topic = MutableLiveData<Resource<Topic>>()
    val topic: LiveData<Resource<Topic>> = _topic

    // Suara milik pengguna saat ini (null = belum memilih)
    private val _myVote = MutableLiveData<Resource<VoteSide?>>()
    val myVote: LiveData<Resource<VoteSide?>> = _myVote

    // null = belum memilih; selain itu Loading / Success / Error
    private val _voteState = MutableLiveData<Resource<VoteSide>?>(null)
    val voteState: LiveData<Resource<VoteSide>?> = _voteState

    private val _arguments = MutableLiveData<Resource<List<ArgumentUi>>>()
    val arguments: LiveData<Resource<List<ArgumentUi>>> = _arguments

    // Keikutsertaan pengguna di ruang ini (null = belum bergabung)
    private val _participation = MutableLiveData<Resource<Participant?>>()
    val participation: LiveData<Resource<Participant?>> = _participation

    // null = belum menghapus; selain itu Loading / Success / Error
    private val _deleteState = MutableLiveData<Resource<Unit>?>(null)
    val deleteState: LiveData<Resource<Unit>?> = _deleteState

    /** Memuat topik. Jika data sudah pernah dimuat, data lama tetap tampil saat dimuat ulang. */
    fun load(id: String) {
        if (loading) return
        loading = true
        if (!hasLoaded) _topic.value = Resource.Loading
        viewModelScope.launch {
            when (val result = repository.getTopic(id)) {
                is Resource.Success -> {
                    hasLoaded = true
                    _topic.value = result
                }
                is Resource.Error -> {
                    // Gagal memuat ulang: pertahankan data lama, kecuali topiknya sudah tidak ada
                    if (!hasLoaded || result.messageRes == R.string.error_topic_not_found) {
                        _topic.value = result
                    }
                }
                Resource.Loading -> Unit
            }
            loading = false
        }
    }

    fun loadMyVote(id: String) {
        val current = _myVote.value
        if (current is Resource.Loading || current is Resource.Success) return
        _myVote.value = Resource.Loading
        viewModelScope.launch {
            _myVote.value = voteRepository.getMyVote(id)
        }
    }

    /**
     * Memuat daftar argumen. Argumen tampil lebih dulu, lalu ringkasan sanggahannya menyusul.
     * Data lama tetap tampil saat dimuat ulang.
     */
    fun loadArguments(id: String) {
        if (argumentsLoading) return
        argumentsLoading = true
        if (!argumentsLoaded) _arguments.value = Resource.Loading
        viewModelScope.launch {
            when (val result = argumentRepository.getArguments(id)) {
                is Resource.Success -> {
                    argumentsLoaded = true
                    val previous = (_arguments.value as? Resource.Success)?.data
                        .orEmpty()
                        .associateBy { it.argument.id }
                    val base = result.data.map { arg ->
                        previous[arg.id]?.copy(argument = arg) ?: ArgumentUi(arg)
                    }
                    _arguments.value = Resource.Success(base)

                    val previews = debateRepository.getRebuttalPreviews(id, result.data.map { it.id })
                    _arguments.value = Resource.Success(
                        base.map { ui ->
                            previews[ui.argument.id]?.let {
                                ui.copy(rebuttalCount = it.count, latestRebuttal = it.latest)
                            } ?: ui
                        }
                    )
                }
                is Resource.Error -> if (!argumentsLoaded) _arguments.value = result
                Resource.Loading -> Unit
            }
            argumentsLoading = false
        }
    }

    /** Memuat keikutsertaan pengguna. Data lama tetap tampil saat dimuat ulang. */
    fun loadParticipation(id: String) {
        if (participationLoading) return
        participationLoading = true
        if (!participationLoaded) _participation.value = Resource.Loading
        viewModelScope.launch {
            when (val result = argumentRepository.getMyParticipation(id)) {
                is Resource.Success -> {
                    participationLoaded = true
                    _participation.value = result
                }
                is Resource.Error -> if (!participationLoaded) _participation.value = result
                Resource.Loading -> Unit
            }
            participationLoading = false
        }
    }

    fun vote(id: String, side: VoteSide) {
        if (_voteState.value is Resource.Loading) return
        val current = _myVote.value
        if (current is Resource.Success && current.data == side) return

        _voteState.value = Resource.Loading
        viewModelScope.launch {
            val result = voteRepository.castVote(id, side)
            if (result is Resource.Success) {
                _myVote.value = Resource.Success(result.data)
            }
            _voteState.value = result
        }
    }

    /** Dipanggil setelah hasil vote ditangani, supaya tidak diproses dua kali. */
    fun voteHandled() {
        _voteState.value = null
    }

    fun delete(id: String) {
        if (_deleteState.value is Resource.Loading) return
        _deleteState.value = Resource.Loading
        viewModelScope.launch {
            _deleteState.value = repository.deleteTopic(id)
        }
    }

    /** Dipanggil setelah hasil hapus ditangani, supaya tidak diproses dua kali. */
    fun deleteHandled() {
        _deleteState.value = null
    }
}