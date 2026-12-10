package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PasswordRepository
import com.example.model.PasswordCategory
import com.example.model.PasswordEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface VaultUiState {
    data object Loading : VaultUiState
    data class Success(val entries: List<PasswordEntry>) : VaultUiState
    data class Error(val message: String) : VaultUiState
}

enum class VaultFilter {
    ALL,
    FAVORITES,
    SOSIAL,
    PERBANKAN,
    KERJA,
    BELANJA,
    LAINNYA
}

class VaultViewModel(
    private val repository: PasswordRepository,
    private val currentUserId: String
) : ViewModel() {

    val entriesState: StateFlow<VaultUiState> = repository.observePasswords(currentUserId)
        .map<List<PasswordEntry>, VaultUiState> { VaultUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing password vault", rootError)
            emit(VaultUiState.Error(rootError.localizedMessage ?: "Gagal memuat data brankas."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = VaultUiState.Loading
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(VaultFilter.ALL)
    val selectedFilter: StateFlow<VaultFilter> = _selectedFilter.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: VaultFilter) {
        _selectedFilter.value = filter
    }

    fun filterEntries(
        entries: List<PasswordEntry>,
        query: String,
        filter: VaultFilter
    ): List<PasswordEntry> {
        val byCategory = when (filter) {
            VaultFilter.ALL -> entries
            VaultFilter.FAVORITES -> entries.filter { it.favorite }
            VaultFilter.SOSIAL -> entries.filter { it.category == PasswordCategory.SOSIAL.label }
            VaultFilter.PERBANKAN -> entries.filter { it.category == PasswordCategory.PERBANKAN.label }
            VaultFilter.KERJA -> entries.filter { it.category == PasswordCategory.KERJA.label }
            VaultFilter.BELANJA -> entries.filter { it.category == PasswordCategory.BELANJA.label }
            VaultFilter.LAINNYA -> entries.filter { it.category == PasswordCategory.LAINNYA.label }
        }
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isEmpty()) return byCategory
        return byCategory.filter { entry ->
            entry.title.lowercase().contains(cleanQuery) ||
                entry.username.lowercase().contains(cleanQuery) ||
                entry.category.lowercase().contains(cleanQuery) ||
                (entry.website?.lowercase()?.contains(cleanQuery) == true)
        }
    }

    fun saveEntry(
        existingEntryId: String?,
        title: String,
        username: String,
        password: String,
        category: PasswordCategory,
        website: String?,
        notes: String?,
        favorite: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingEntryId.isNullOrBlank()) {
                repository.addPassword(
                    userId = currentUserId,
                    title = title,
                    username = username,
                    password = password,
                    category = category,
                    website = website,
                    notes = notes,
                    favorite = favorite
                )
            } else {
                repository.updatePassword(
                    userId = currentUserId,
                    entryId = existingEntryId,
                    title = title,
                    username = username,
                    password = password,
                    category = category,
                    website = website,
                    notes = notes,
                    favorite = favorite
                )
            }
            _isSaving.value = false
            onResult(result)
        }
    }

    fun toggleFavorite(entry: PasswordEntry, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.toggleFavorite(
                userId = currentUserId,
                entryId = entry.id,
                favorite = !entry.favorite
            )
            result.onFailure { error ->
                onError(error.localizedMessage ?: "Gagal memperbarui status favorit.")
            }
        }
    }

    fun deleteEntry(entry: PasswordEntry, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = repository.deletePassword(currentUserId, entry.id)
            onResult(result)
        }
    }

    private companion object {
        const val TAG = "VaultVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
