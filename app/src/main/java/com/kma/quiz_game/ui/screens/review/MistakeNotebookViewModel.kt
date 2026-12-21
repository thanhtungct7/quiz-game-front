package com.kma.quiz_game.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.MistakeDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.MistakeFilter
import com.kma.quiz_game.data.repository.ReviewRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MistakeNotebookUiState(
    val filter: MistakeFilter = MistakeFilter.ACTIVE,
    val items: List<MistakeDto> = emptyList(),
    val total: Int = 0,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val expandedId: String? = null,
    val errorMessage: String? = null,
) {
    val canLoadMore: Boolean get() = items.size < total && !isLoading && !isLoadingMore
}

/** Sổ lỗi sai: mọi câu từng trả lời sai, câu sai gần nhất lên đầu, tải thêm theo trang. */
class MistakeNotebookViewModel(private val reviewRepository: ReviewRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MistakeNotebookUiState())
    val uiState: StateFlow<MistakeNotebookUiState> = _uiState.asStateFlow()
    private var loading: Job? = null

    init {
        reload()
    }

    fun setFilter(filter: MistakeFilter) {
        if (filter == _uiState.value.filter) return
        _uiState.value = MistakeNotebookUiState(filter = filter)
        reload()
    }

    fun toggle(challengeId: String) = _uiState.update {
        it.copy(expandedId = if (it.expandedId == challengeId) null else challengeId)
    }

    fun reload() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val filter = _uiState.value.filter
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            reviewRepository.mistakes(filter, PAGE_SIZE, 0)
                .onSuccess { page ->
                    _uiState.update { it.copy(isLoading = false, items = page.items, total = page.total) }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.toUserMessage()) }
                }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.canLoadMore) return
        loading = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            reviewRepository.mistakes(state.filter, PAGE_SIZE, state.items.size)
                .onSuccess { page ->
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            items = (it.items + page.items).distinctBy(MistakeDto::challengeId),
                            total = page.total,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoadingMore = false, errorMessage = error.toUserMessage()) }
                }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
