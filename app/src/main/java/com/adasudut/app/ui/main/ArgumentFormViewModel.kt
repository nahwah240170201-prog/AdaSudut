package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.model.Participant
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.data.repository.ArgumentRepository
import com.adasudut.app.util.Resource
import kotlinx.coroutines.launch

class ArgumentFormViewModel : ViewModel() {

    private val repository = ArgumentRepository()

    // Keikutsertaan pengguna: menentukan apakah sisi debat masih bisa dipilih
    private val _participation = MutableLiveData<Resource<Participant?>>()
    val participation: LiveData<Resource<Participant?>> = _participation

    // null = belum mengirim; selain itu Loading / Success / Error
    private val _postState = MutableLiveData<Resource<Unit>?>(null)
    val postState: LiveData<Resource<Unit>?> = _postState

    fun loadParticipation(topicId: String) {
        val current = _participation.value
        if (current is Resource.Loading || current is Resource.Success) return
        _participation.value = Resource.Loading
        viewModelScope.launch {
            _participation.value = repository.getMyParticipation(topicId)
        }
    }

    fun post(topicId: String, side: VoteSide, klaim: String, alasan: String, sumber: String) {
        if (_postState.value is Resource.Loading) return
        _postState.value = Resource.Loading
        viewModelScope.launch {
            _postState.value = when (
                val result = repository.postArgument(topicId, side, klaim, alasan, sumber)
            ) {
                is Resource.Success -> Resource.Success(Unit)
                is Resource.Error -> result
                Resource.Loading -> Resource.Loading
            }
        }
    }

    /** Dipanggil setelah hasil kirim ditangani, supaya tidak diproses dua kali. */
    fun postHandled() {
        _postState.value = null
    }
}