package com.dayone.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dayone.app.domain.formatter.BabyTitleFormatter
import com.dayone.app.domain.formatter.normalizeWhitespace
import com.dayone.app.domain.model.BabyGender
import com.dayone.app.domain.model.BabyProfile
import com.dayone.app.domain.repository.DayOneRepository
import com.dayone.app.domain.storage.BabyPhotoStore
import com.dayone.app.ui.util.singleViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BabyProfileUiState(
    val nameInput: String = "",
    val selectedGender: BabyGender? = null,
    val birthDate: LocalDate? = null,
    val photoPath: String? = null,
    val recordAlertsEnabled: Boolean = true,
    val isOnboarding: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isProcessingPhoto: Boolean = false,
    val validationError: String? = null,
) {
    val previewTitle: String
        get() = BabyTitleFormatter.formatCalendarTitle(nameInput, selectedGender)
}

class BabyProfileViewModel(
    isOnboarding: Boolean,
    private val repository: DayOneRepository,
    private val photoStore: BabyPhotoStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BabyProfileUiState(isOnboarding = isOnboarding),
    )
    val uiState: StateFlow<BabyProfileUiState> = _uiState.asStateFlow()

    private var persistedPhotoPath: String? = null
    private val temporaryImportedPaths = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            val existing = repository.getBabyProfile()
            persistedPhotoPath = existing?.photoPath
            _uiState.update { current ->
                current.copy(
                    nameInput = existing?.name.orEmpty(),
                    selectedGender = existing?.gender,
                    birthDate = existing?.birthDate,
                    photoPath = existing?.photoPath,
                    recordAlertsEnabled = existing?.recordAlertsEnabled ?: true,
                    isLoading = false,
                )
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(nameInput = value, validationError = null) }
    }

    fun onGenderSelect(gender: BabyGender) {
        _uiState.update { it.copy(selectedGender = gender, validationError = null) }
    }

    fun onBirthDateSelect(date: LocalDate) {
        _uiState.update { it.copy(birthDate = date, validationError = null) }
    }

    fun onClearBirthDate() {
        _uiState.update { it.copy(birthDate = null, validationError = null) }
    }

    fun onPhotoPicked(uriString: String) {
        if (_uiState.value.isProcessingPhoto || _uiState.value.isSaving) return

        _uiState.update { it.copy(isProcessingPhoto = true, validationError = null) }
        viewModelScope.launch {
            val result = photoStore.importPhoto(uriString)
            result.fold(
                onSuccess = { importedPath ->
                    temporaryImportedPaths.add(importedPath)
                    _uiState.update {
                        it.copy(
                            photoPath = importedPath,
                            isProcessingPhoto = false,
                            validationError = null,
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isProcessingPhoto = false,
                            validationError = "Δεν ήταν δυνατή η φόρτωση της φωτογραφίας. Δοκιμάστε άλλη εικόνα.",
                        )
                    }
                },
            )
        }
    }

    fun onRemovePhoto() {
        _uiState.update { it.copy(photoPath = null, validationError = null) }
    }

    fun onToggleRecordAlerts(enabled: Boolean) {
        _uiState.update { it.copy(recordAlertsEnabled = enabled) }
        if (!_uiState.value.isOnboarding) {
            viewModelScope.launch {
                val existing = repository.getBabyProfile()
                val updated = (existing ?: BabyProfile(isOnboardingCompleted = true)).copy(
                    recordAlertsEnabled = enabled,
                )
                repository.saveBabyProfile(updated)
            }
        }
    }

    fun onDiscardTemporaryPhotos() {
        if (temporaryImportedPaths.isEmpty()) return
        viewModelScope.launch {
            deleteTemporaryPhotos()
        }
    }

    private suspend fun deleteTemporaryPhotos() {
        val toDelete = temporaryImportedPaths.filter { it != persistedPhotoPath }
        temporaryImportedPaths.clear()
        toDelete.forEach { path ->
            photoStore.deletePhoto(path)
        }
    }

    fun onSave(onSaved: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving || current.isProcessingPhoto) return

        val trimmedName = normalizeWhitespace(current.nameInput).orEmpty()
        if (trimmedName.isNotBlank() && current.selectedGender == null) {
            _uiState.update {
                it.copy(
                    validationError = "Επιλέξτε φύλο (Αγόρι ή Κορίτσι) ώστε ο τίτλος να εμφανίζεται σωστά.",
                )
            }
            return
        }

        _uiState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            val savedPhotoPath = current.photoPath?.takeIf { it.isNotBlank() }
            repository.saveBabyProfile(
                BabyProfile(
                    name = trimmedName,
                    gender = current.selectedGender,
                    birthDate = current.birthDate,
                    isOnboardingCompleted = true,
                    photoPath = savedPhotoPath,
                    recordAlertsEnabled = current.recordAlertsEnabled,
                ),
            )
            photoStore.cleanupUnusedPhotos(savedPhotoPath)
            persistedPhotoPath = savedPhotoPath
            temporaryImportedPaths.clear()
            _uiState.update { it.copy(isSaving = false) }
            onSaved()
        }
    }

    fun onSkipOnboarding(onSkipped: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving || current.isProcessingPhoto) return

        _uiState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            deleteTemporaryPhotos()

            val existing = repository.getBabyProfile()
            val profileToSave = (existing ?: BabyProfile()).copy(isOnboardingCompleted = true)
            repository.saveBabyProfile(profileToSave)
            _uiState.update { it.copy(isSaving = false) }
            onSkipped()
        }
    }

    companion object {
        fun factory(
            isOnboarding: Boolean,
            repository: DayOneRepository,
            photoStore: BabyPhotoStore,
        ): ViewModelProvider.Factory = singleViewModelFactory {
            BabyProfileViewModel(
                isOnboarding = isOnboarding,
                repository = repository,
                photoStore = photoStore,
            )
        }
    }
}
