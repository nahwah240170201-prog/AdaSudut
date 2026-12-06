package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.model.LeaderboardData
import com.adasudut.app.data.model.UserProfile
import com.adasudut.app.data.repository.LeaderboardRepository
import com.adasudut.app.data.repository.ProfileStatsRepository
import com.adasudut.app.data.repository.TopicRepository
import com.adasudut.app.data.repository.UserRepository
import com.adasudut.app.util.Resource
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class ProfileViewModel : ViewModel() {

    private val repository = UserRepository()
    private val statsRepository = ProfileStatsRepository()
    private val topicRepository = TopicRepository()
    private val leaderboardRepository = LeaderboardRepository()
    private val auth = FirebaseAuth.getInstance()

    /** Dipakai sebagai cadangan agar header profil tidak kosong saat data profil belum termuat. */
    val authName: String get() = auth.currentUser?.displayName.orEmpty()
    val authEmail: String get() = auth.currentUser?.email.orEmpty()

    private var extrasLoaded = false
    private var extrasLoading = false

    private var leaderboardLoaded = false
    private var leaderboardLoading = false

    private val _profile = MutableLiveData<Resource<UserProfile>>()
    val profile: LiveData<Resource<UserProfile>> = _profile

    private val _extras = MutableLiveData<Resource<ProfileExtras>>()
    val extras: LiveData<Resource<ProfileExtras>> = _extras

    private val _leaderboard = MutableLiveData<Resource<LeaderboardData>>()
    val leaderboard: LiveData<Resource<LeaderboardData>> = _leaderboard

    init {
        loadProfile()
        loadExtras()
        loadLeaderboard()
    }

    fun loadProfile() {
        _profile.value = Resource.Loading
        viewModelScope.launch {
            _profile.value = repository.getProfile()
        }
    }

    /** Memuat statistik dan topik saya. Data lama tetap tampil saat dimuat ulang. */
    fun loadExtras() {
        if (extrasLoading) return
        extrasLoading = true
        if (!extrasLoaded) _extras.value = Resource.Loading

        viewModelScope.launch {
            val statsJob = async { statsRepository.getStats() }
            val topicsJob = async { topicRepository.getMyTopics() }
            val stats = statsJob.await()
            val topics = topicsJob.await()

            if (stats is Resource.Success && topics is Resource.Success) {
                extrasLoaded = true
                _extras.value = Resource.Success(ProfileExtras(stats.data, topics.data))
            } else if (!extrasLoaded) {
                val failure = (stats as? Resource.Error) ?: (topics as? Resource.Error)
                if (failure != null) _extras.value = failure
            }
            extrasLoading = false
        }
    }

    /** Memuat peringkat mingguan. Dipisah dari statistik supaya kegagalannya tidak mengganggu profil. */
    fun loadLeaderboard() {
        if (leaderboardLoading) return
        leaderboardLoading = true
        if (!leaderboardLoaded) _leaderboard.value = Resource.Loading

        viewModelScope.launch {
            when (val result = leaderboardRepository.getWeekly()) {
                is Resource.Success -> {
                    leaderboardLoaded = true
                    _leaderboard.value = result
                }
                is Resource.Error -> if (!leaderboardLoaded) _leaderboard.value = result
                Resource.Loading -> Unit
            }
            leaderboardLoading = false
        }
    }

    fun reloadAll() {
        loadProfile()
        loadExtras()
        loadLeaderboard()
    }

    fun logout() = repository.logout()
}