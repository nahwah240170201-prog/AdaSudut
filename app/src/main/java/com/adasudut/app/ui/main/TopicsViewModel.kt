package com.adasudut.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.repository.AuthRepository
import com.adasudut.app.data.repository.TopicRepository
import com.adasudut.app.util.Resource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

class TopicsViewModel : ViewModel() {

    private val repository = TopicRepository()
    private val authRepository = AuthRepository()

    /** Nama pengguna saat ini, dipakai untuk sapaan di layar Hari Ini. */
    val displayName: String
        get() = authRepository.displayName

    // Topik yang boleh dilihat (topik resmi untuk tanggal mendatang disembunyikan)
    private var visibleTopics: List<Topic> = emptyList()

    var hasLoaded = false
        private set

    var filter = ExploreFilter()
        private set

    private val _state = MutableLiveData<Resource<List<Topic>>>()
    val state: LiveData<Resource<List<Topic>>> = _state

    private val _today = MutableLiveData<List<Topic>>(emptyList())
    val today: LiveData<List<Topic>> = _today

    private val _explore = MutableLiveData<List<Topic>>(emptyList())
    val explore: LiveData<List<Topic>> = _explore

    // "Sedang ramai": maksimal 3 topik aktif dengan suara terbanyak
    private val _trending = MutableLiveData<List<Topic>>(emptyList())
    val trending: LiveData<List<Topic>> = _trending


    init {
        refresh()
    }

    fun refresh() {
        if (_state.value is Resource.Loading) return
        _state.value = Resource.Loading
        viewModelScope.launch {
            when (val result = repository.getTopics()) {
                is Resource.Success -> {
                    val todayKey = todayKey()
                    visibleTopics = result.data.filter {
                        !it.isOfficial || it.tanggalTampil <= todayKey
                    }
                    hasLoaded = true
                    _today.value = buildToday(todayKey)
                    _explore.value = applyFilter()
                    _trending.value = buildTrending()
                    _state.value = result
                }
                is Resource.Error -> _state.value = result
                Resource.Loading -> Unit
            }
        }
    }

    /** Dipanggil setelah error saat memuat ulang sudah ditampilkan, supaya tidak muncul lagi. */
    fun errorShown() {
        if (_state.value is Resource.Error) {
            _state.value = Resource.Success(visibleTopics)
        }
    }

    /** Mengganti seluruh filter sekaligus (dipakai tombol menu cepat di layar Hari Ini). */
    fun setFilter(newFilter: ExploreFilter) = updateFilter { newFilter }

    fun setQuery(query: String) = updateFilter { it.copy(query = query) }

    fun setCategory(category: String?) = updateFilter { it.copy(category = category) }

    fun setStatus(status: StatusFilter) = updateFilter { it.copy(status = status) }

    fun setSort(sort: SortOrder) = updateFilter { it.copy(sort = sort) }

    private fun updateFilter(change: (ExploreFilter) -> ExploreFilter) {
        val updated = change(filter)
        if (updated == filter) return
        filter = updated
        _explore.value = applyFilter()
    }

    /** Topik resmi hari ini di paling atas, lalu topik pengguna yang masih aktif. */
    private fun buildToday(todayKey: String): List<Topic> =
        visibleTopics
            .filter {
                (it.isOfficial && it.tanggalTampil == todayKey) || (!it.isOfficial && it.isOpen)
            }
            .sortedWith(
                compareByDescending<Topic> { it.isOfficial }.thenByDescending { it.dibuat }
            )

    private fun buildTrending(): List<Topic> =
        visibleTopics
            .filter { it.isOpen && it.totalVotes > 0 }
            .sortedByDescending { it.totalVotes }
            .take(3)

    private fun applyFilter(): List<Topic> {
        val query = filter.query.trim()
        val filtered = visibleTopics.filter { topic ->
            (query.isEmpty() ||
                topic.judul.contains(query, ignoreCase = true) ||
                topic.deskripsi.contains(query, ignoreCase = true)) &&
                (filter.category == null || topic.kategori == filter.category) &&
                when (filter.status) {
                    StatusFilter.ALL -> true
                    StatusFilter.ACTIVE -> topic.isOpen
                    StatusFilter.CLOSED -> !topic.isOpen
                }
        }
        return when (filter.sort) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.dibuat }
            SortOrder.POPULAR -> filtered.sortedByDescending { it.totalVotes }
        }
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}