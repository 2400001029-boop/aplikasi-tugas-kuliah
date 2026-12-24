package com.example.ui.education

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.unwrapFirestoreFailure
import com.example.data.repository.EducationRepository
import com.example.domain.model.EducationModule
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class EducationViewModel(
    educationRepository: EducationRepository
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow("Semua")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    val modulesState: StateFlow<UiState<List<EducationModule>>> = combine(
        educationRepository.observePublishedModules(),
        _selectedCategory
    ) { modules, category ->
        val filtered = if (category == "Semua") {
            modules
        } else {
            modules.filter { it.category == category }
        }
        if (filtered.isEmpty()) UiState.Empty else UiState.Success(filtered)
    }.catch { error ->
        val root = unwrapFirestoreFailure(error)
        Log.w(TAG, "Error observing education modules", root)
        emit(UiState.Error(root.localizedMessage ?: "Gagal memuat modul edukasi."))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    private companion object {
        const val TAG = "EducationVM"
    }
}
