package com.adasudut.app.ui.main

enum class StatusFilter { ALL, ACTIVE, CLOSED }

enum class SortOrder { NEWEST, POPULAR }

data class ExploreFilter(
    val query: String = "",
    val category: String? = null,
    val status: StatusFilter = StatusFilter.ACTIVE,
    val sort: SortOrder = SortOrder.NEWEST
) {
    /** True jika pengguna sedang mencari atau memfilter di luar pengaturan bawaan. */
    val hasActiveFilter: Boolean
        get() = query.isNotBlank() || category != null || status != StatusFilter.ACTIVE
}