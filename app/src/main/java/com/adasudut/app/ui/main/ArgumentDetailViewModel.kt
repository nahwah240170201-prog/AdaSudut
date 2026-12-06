package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.model.Argument
import com.adasudut.app.data.model.Participant
import com.adasudut.app.data.model.Rebuttal
import com.adasudut.app.data.model.Reply
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.repository.ArgumentRepository
import com.adasudut.app.data.repository.ConvincingResult
import com.adasudut.app.data.repository.DebateRepository
import com.adasudut.app.data.repository.ReportRepository
import com.adasudut.app.data.repository.TopicRepository
import com.adasudut.app.util.Resource
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** Argumen beserta topiknya: keduanya dibutuhkan untuk menampilkan layar detail argumen. */
data class ArgumentContext(val argument: Argument, val topic: Topic)

class ArgumentDetailViewModel : ViewModel() {

    private val argumentRepository = ArgumentRepository()
    private val topicRepository = TopicRepository()
    private val debateRepository = DebateRepository()
    private val reportRepository = ReportRepository()

    val currentUid: String?
        get() = topicRepository.currentUid

    private var coreLoaded = false
    private var loading = false

    private val _core = MutableLiveData<Resource<ArgumentContext>>()
    val core: LiveData<Resource<ArgumentContext>> = _core

    private val _rebuttals = MutableLiveData<Resource<List<Rebuttal>>>()
    val rebuttals: LiveData<Resource<List<Rebuttal>>> = _rebuttals

    // Balasan per sanggahan (kunci = id sanggahan). Dimuat setelah daftar sanggahan.
    private val _replies = MutableLiveData<Map<String, List<Reply>>>(emptyMap())
    val replies: LiveData<Map<String, List<Reply>>> = _replies

    // Hasil aksi sekali jalan: null = belum ada; selain itu Loading / Success / Error
    private val _replyState = MutableLiveData<Resource<Unit>?>(null)
    val replyState: LiveData<Resource<Unit>?> = _replyState

    private val _editState = MutableLiveData<Resource<Unit>?>(null)
    val editState: LiveData<Resource<Unit>?> = _editState

    private val _deleteState = MutableLiveData<Resource<Unit>?>(null)
    val deleteState: LiveData<Resource<Unit>?> = _deleteState

    private val _reportState = MutableLiveData<Resource<Unit>?>(null)
    val reportState: LiveData<Resource<Unit>?> = _reportState

    // Apakah pengguna saat ini sudah menilai argumen ini meyakinkan
    private val _convinced = MutableLiveData<Resource<Boolean>>()
    val convinced: LiveData<Resource<Boolean>> = _convinced

    private val _participation = MutableLiveData<Resource<Participant?>>()
    val participation: LiveData<Resource<Participant?>> = _participation

    // null = belum menilai; selain itu Loading / Success / Error
    private val _convinceState = MutableLiveData<Resource<ConvincingResult>?>(null)
    val convinceState: LiveData<Resource<ConvincingResult>?> = _convinceState

    // null = belum mengirim; selain itu Loading / Success / Error
    private val _rebuttalState = MutableLiveData<Resource<Unit>?>(null)
    val rebuttalState: LiveData<Resource<Unit>?> = _rebuttalState

    /** Memuat semua data layar. Data lama tetap tampil jika memuat ulang gagal. */
    fun load(topicId: String, argId: String) {
        if (loading) return
        loading = true
        if (!coreLoaded) _core.value = Resource.Loading
        if (_rebuttals.value == null) _rebuttals.value = Resource.Loading
        if (_convinced.value == null) _convinced.value = Resource.Loading
        if (_participation.value == null) _participation.value = Resource.Loading

        viewModelScope.launch {
            val argumentJob = async { argumentRepository.getArgument(topicId, argId) }
            val topicJob = async { topicRepository.getTopic(topicId) }
            val rebuttalsJob = async { debateRepository.getRebuttals(topicId, argId) }
            val convincedJob = async { debateRepository.hasConvinced(topicId, argId) }
            val participationJob = async { argumentRepository.getMyParticipation(topicId) }

            applyCore(argumentJob.await(), topicJob.await())
            _rebuttals.setResult(rebuttalsJob.await())
            loadReplies(topicId, argId)
            _convinced.setResult(convincedJob.await())
            _participation.setResult(participationJob.await())
            loading = false
        }
    }

    /** Memuat balasan untuk semua sanggahan yang sudah ada. */
    private suspend fun loadReplies(topicId: String, argId: String) {
        val list = (_rebuttals.value as? Resource.Success)?.data.orEmpty()
        if (list.isEmpty()) return
        _replies.value = debateRepository.getReplies(topicId, argId, list.map { it.id })
    }

    private fun applyCore(argument: Resource<Argument>, topic: Resource<Topic>) {
        if (argument is Resource.Success && topic is Resource.Success) {
            coreLoaded = true
            _core.value = Resource.Success(ArgumentContext(argument.data, topic.data))
            return
        }
        // Gagal memuat ulang: pertahankan data lama
        if (coreLoaded) return
        _core.value = when {
            argument is Resource.Error -> argument
            topic is Resource.Error -> topic
            else -> Resource.Loading
        }
    }

    private fun <T> MutableLiveData<Resource<T>>.setResult(result: Resource<T>) {
        if (result is Resource.Error && value is Resource.Success) return
        value = result
    }

    fun toggleConvincing(topicId: String, argId: String) {
        if (_convinceState.value is Resource.Loading) return
        _convinceState.value = Resource.Loading
        viewModelScope.launch {
            val result = debateRepository.toggleConvincing(topicId, argId)
            if (result is Resource.Success) {
                _convinced.value = Resource.Success(result.data.convinced)
                val context = (_core.value as? Resource.Success)?.data
                if (context != null) {
                    val updated = context.argument.copy(jumlahMeyakinkan = result.data.count)
                    _core.value = Resource.Success(context.copy(argument = updated))
                }
            }
            _convinceState.value = result
        }
    }

    fun postRebuttal(topicId: String, argId: String, isi: String) {
        if (_rebuttalState.value is Resource.Loading) return
        _rebuttalState.value = Resource.Loading
        viewModelScope.launch {
            val result = debateRepository.postRebuttal(topicId, argId, isi)
            if (result is Resource.Success) {
                // Muat ulang daftar sanggahan dan sisa jatah
                _rebuttals.setResult(debateRepository.getRebuttals(topicId, argId))
                _participation.setResult(argumentRepository.getMyParticipation(topicId))
            }
            _rebuttalState.value = result
        }
    }

    /** Dipanggil setelah hasil kirim ditangani, supaya tidak diproses dua kali. */
    fun rebuttalHandled() {
        _rebuttalState.value = null
    }

    fun postReply(topicId: String, argId: String, rebuttalId: String, isi: String) {
        if (_replyState.value is Resource.Loading) return
        _replyState.value = Resource.Loading
        viewModelScope.launch {
            val result = debateRepository.postReply(topicId, argId, rebuttalId, isi)
            if (result is Resource.Success) loadReplies(topicId, argId)
            _replyState.value = result
        }
    }

    fun replyHandled() {
        _replyState.value = null
    }

    fun editArgument(topicId: String, argId: String, klaim: String, alasan: String, sumber: String) {
        if (_editState.value is Resource.Loading) return
        _editState.value = Resource.Loading
        viewModelScope.launch {
            val result = argumentRepository.updateArgument(topicId, argId, klaim, alasan, sumber)
            if (result is Resource.Success) {
                // Perbarui tampilan langsung tanpa memuat ulang seluruh layar
                val context = (_core.value as? Resource.Success)?.data
                if (context != null) {
                    val updated = context.argument.copy(
                        klaim = klaim.trim(),
                        alasan = alasan.trim(),
                        sumber = sumber.trim(),
                        diedit = System.currentTimeMillis()
                    )
                    _core.value = Resource.Success(context.copy(argument = updated))
                }
            }
            _editState.value = result
        }
    }

    fun editHandled() {
        _editState.value = null
    }

    fun deleteArgument(topicId: String, argId: String) {
        if (_deleteState.value is Resource.Loading) return
        _deleteState.value = Resource.Loading
        viewModelScope.launch {
            _deleteState.value = argumentRepository.deleteArgument(topicId, argId)
        }
    }

    fun deleteHandled() {
        _deleteState.value = null
    }

    /** Melaporkan argumen ini (rebuttalId null) atau salah satu sanggahannya. */
    fun report(topicId: String, argId: String, rebuttalId: String?, reason: String) {
        if (_reportState.value is Resource.Loading) return
        _reportState.value = Resource.Loading
        viewModelScope.launch {
            _reportState.value = reportRepository.report(topicId, argId, rebuttalId, reason)
        }
    }

    fun reportHandled() {
        _reportState.value = null
    }
}