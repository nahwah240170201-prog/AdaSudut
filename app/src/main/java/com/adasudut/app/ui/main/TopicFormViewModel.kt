package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.TopicPreset
import com.adasudut.app.data.repository.TopicRepository
import com.adasudut.app.util.Resource
import kotlinx.coroutines.launch

class TopicFormViewModel : ViewModel() {

    private val repository = TopicRepository()
    
    /** True jika form edit sudah diisi data topik. Mencegah ketikan tertimpa saat layar diputar. */
    var formFilled = false

    // Dipakai pada mode edit: data topik yang akan diubah
    private val _topic = MutableLiveData<Resource<Topic>?>(null)
    val topic: LiveData<Resource<Topic>?> = _topic

    // null = belum menyimpan; selain itu Loading / Success / Error
    private val _saveState = MutableLiveData<Resource<Unit>?>(null)
    val saveState: LiveData<Resource<Unit>?> = _saveState

    fun loadTopic(id: String) {
        val current = _topic.value
        if (current is Resource.Loading || current is Resource.Success) return
        _topic.value = Resource.Loading
        viewModelScope.launch {
            _topic.value = repository.getTopic(id)
        }
    }

    fun create(
        judul: String,
        deskripsi: String,
        kategori: String,
        durasiJam: Int,
        preset: TopicPreset
    ) {
        if (_saveState.value is Resource.Loading) return
        _saveState.value = Resource.Loading
        viewModelScope.launch {
            _saveState.value = when (
                val result = repository.createTopic(judul, deskripsi, kategori, durasiJam, preset)
            ) {
                is Resource.Success -> Resource.Success(Unit)
                is Resource.Error -> result
                Resource.Loading -> Resource.Loading
            }
        }
    }

    fun update(id: String, judul: String, deskripsi: String, kategori: String) {
        if (_saveState.value is Resource.Loading) return
        _saveState.value = Resource.Loading
        viewModelScope.launch {
            _saveState.value = repository.updateTopic(id, judul, deskripsi, kategori)
        }
    }

    /** Dipanggil setelah hasil simpan ditangani, supaya tidak diproses dua kali. */
    fun saveHandled() {
        _saveState.value = null
    }
}