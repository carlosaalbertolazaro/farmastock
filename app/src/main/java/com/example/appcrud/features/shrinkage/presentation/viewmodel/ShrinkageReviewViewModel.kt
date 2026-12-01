package com.example.appcrud.features.shrinkage.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReport
import com.example.appcrud.features.shrinkage.domain.usecase.ObserveShrinkageReportsUseCase
import com.example.appcrud.features.shrinkage.domain.usecase.RefreshShrinkageReportsUseCase
import com.example.appcrud.features.shrinkage.domain.usecase.ReviewShrinkageReportUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ShrinkageReviewUiState(
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val reports: List<ShrinkageReport> = emptyList(),
    val errorMessage: String? = null,
)

@HiltViewModel
class ShrinkageReviewViewModel @Inject constructor(
    private val observeReports: ObserveShrinkageReportsUseCase,
    private val refreshReports: RefreshShrinkageReportsUseCase,
    private val reviewReport: ReviewShrinkageReportUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ShrinkageReviewUiState())
    val uiState: StateFlow<ShrinkageReviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeReports().collect { reports ->
                _uiState.update {
                    it.copy(
                        reports = reports,
                        isLoading = if (reports.isNotEmpty()) false else it.isLoading,
                        errorMessage = if (reports.isNotEmpty()) null else it.errorMessage,
                    )
                }
            }
        }
        loadReports()
    }

    fun loadReports() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = refreshReports()
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    isOffline = result.isFailure,
                    errorMessage = if (result.isFailure && state.reports.isEmpty()) {
                        result.exceptionOrNull()?.message
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun review(reportId: String, approved: Boolean) {
        viewModelScope.launch {
            reviewReport(reportId, approved).onFailure { error ->
                _uiState.update { it.copy(errorMessage = error.message) }
            }
        }
    }
}
