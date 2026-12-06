package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.data.repository.VoteRepository
import com.adasudut.app.util.Resource
import kotlinx.coroutines.launch

class DailyVoteViewModel : ViewModel() {

    private val repository = VoteRepository()

    private var loadedFor: String? = null

    private val _myVote = MutableLiveData<Resource<VoteSide?>>()
    val myVote: LiveData<Resource<VoteSide?>> = _myVote

    // null = belum memilih; selain itu Loading / Success / Error
    private val _voteState = MutableLiveData<Resource<VoteSide>?>(null)
    val voteState: LiveData<Resource<VoteSide>?> = _voteState

    /** Memaksa suara dimuat ulang pada pemanggilan berikutnya (misalnya setelah kembali dari layar detail). */
    fun invalidate() {
        loadedFor = null
    }

    fun loadMyVote(topicId: String) {
        if (loadedFor == topicId && _myVote.value !is Resource.Error) return
        loadedFor = topicId
        // Data lama tetap tampil selama dimuat ulang
        if (_myVote.value !is Resource.Success) _myVote.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.getMyVote(topicId)
            if (result is Resource.Success || _myVote.value !is Resource.Success) {
                _myVote.value = result
            }
        }
    }

    fun vote(topicId: String, side: VoteSide) {
        if (_voteState.value is Resource.Loading) return
        val current = _myVote.value
        if (current is Resource.Success && current.data == side) return

        _voteState.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.castVote(topicId, side)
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
}