package com.adasudut.app.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.repository.AuthRepository
import com.adasudut.app.util.Resource
import kotlinx.coroutines.launch

class AuthViewModel : ViewModel() {

    private val repository = AuthRepository()

    // null = belum ada proses; selain itu Loading / Success / Error
    private val _state = MutableLiveData<Resource<Unit>?>(null)
    val state: LiveData<Resource<Unit>?> = _state

    fun login(email: String, password: String) {
        if (_state.value is Resource.Loading) return
        _state.value = Resource.Loading
        viewModelScope.launch {
            _state.value = repository.login(email, password)
        }
    }

    fun register(name: String, username: String, email: String, password: String) {
        if (_state.value is Resource.Loading) return
        _state.value = Resource.Loading
        viewModelScope.launch {
            _state.value = repository.register(name, username, email, password)
        }
    }
}