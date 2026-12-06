package com.adasudut.app.ui.main

import androidx.core.view.isVisible
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.adasudut.app.data.model.Topic
import com.adasudut.app.databinding.LayoutListStatesBinding
import com.adasudut.app.util.Resource

/** Mengatur tampilan loading, kosong, dan error untuk layar berisi daftar topik. */
fun renderListState(
    states: LayoutListStatesBinding,
    swipe: SwipeRefreshLayout,
    state: Resource<List<Topic>>?,
    hasLoaded: Boolean,
    isListEmpty: Boolean
) {
    val loading = state is Resource.Loading
    swipe.isRefreshing = loading && hasLoaded
    states.progress.isVisible = loading && !hasLoaded
    states.layoutError.isVisible = state is Resource.Error && !hasLoaded
    states.layoutEmpty.isVisible = hasLoaded && isListEmpty
    if (state is Resource.Error) {
        states.tvErrorMessage.setText(state.messageRes)
    }
}