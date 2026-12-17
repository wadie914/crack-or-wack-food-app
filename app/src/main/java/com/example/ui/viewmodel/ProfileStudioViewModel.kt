package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.GeminiAiService
import com.example.data.media.ExifScrubber
import com.example.data.model.AuthorMode
import com.example.data.model.DishReview
import com.example.data.model.FlavorDna
import com.example.data.model.UserProfile
import com.example.data.repository.CrackOrWackRepository
import com.google.firebase.ai.type.QuotaExceededException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MascotGenUiState {
    data object Idle : MascotGenUiState
    data object Loading : MascotGenUiState
    data class Success(val bitmap: Bitmap, val savedPath: String) : MascotGenUiState
    data class Error(val message: String) : MascotGenUiState
}

class ProfileStudioViewModel(
    private val repository: CrackOrWackRepository,
    private val aiService: GeminiAiService
) : ViewModel() {

    private val _mascotState = MutableStateFlow<MascotGenUiState>(MascotGenUiState.Idle)
    val mascotState: StateFlow<MascotGenUiState> = _mascotState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun saveProfile(
        displayName: String,
        avatarHandle: String,
        activeMode: AuthorMode,
        bio: String,
        homeCity: String,
        cuisinesRaw: String,
        mascotAvatarPath: String? = null,
        mascotPrompt: String? = null
    ) {
        viewModelScope.launch {
            val cuisines = cuisinesRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(10)
            val result = repository.updateUserProfile(
                displayName = displayName,
                avatarHandle = avatarHandle,
                activeMode = activeMode,
                bio = bio,
                homeCity = homeCity,
                favoriteCuisines = cuisines,
                mascotAvatarPath = mascotAvatarPath,
                mascotPrompt = mascotPrompt
            )
            result.onSuccess {
                _feedbackMessage.value = "Profile Studio saved!"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to update profile."
            }
        }
    }

    fun generateMascotAvatar(
        context: Context,
        promptConcept: String,
        profile: UserProfile
    ) {
        viewModelScope.launch {
            _mascotState.value = MascotGenUiState.Loading
            try {
                val bitmap = aiService.generateFoodMascotAvatar(
                    mascotConcept = promptConcept,
                    flavorDna = profile.flavorDnaModel()
                )
                val savedFile = ExifScrubber.saveScrubbedBitmap(context, bitmap, prefix = "mascot")
                repository.updateUserProfile(
                    displayName = profile.displayName,
                    avatarHandle = profile.avatarHandle,
                    activeMode = AuthorMode.AVATAR,
                    bio = profile.bio,
                    homeCity = profile.homeCity,
                    favoriteCuisines = profile.favoriteCuisines,
                    mascotAvatarPath = savedFile.absolutePath,
                    mascotPrompt = promptConcept
                )
                _mascotState.value = MascotGenUiState.Success(bitmap, savedFile.absolutePath)
                _feedbackMessage.value = "Gemini Mascot Avatar equipped!"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Mascot generation timed out", e)
                _mascotState.value = MascotGenUiState.Error("Mascot generation timed out after 60s. Please retry.")
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "Mascot quota exceeded", e)
                _mascotState.value = MascotGenUiState.Error("Image generation quota exceeded. Please try again later.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mascot generation failed", e)
                _mascotState.value = MascotGenUiState.Error(e.localizedMessage ?: "Mascot avatar generation failed.")
            }
        }
    }

    fun updateFlavorDna(flavorDna: FlavorDna) {
        viewModelScope.launch {
            val res = repository.completeCalibration(flavorDna)
            res.onSuccess {
                _feedbackMessage.value = "Flavor DNA updated!"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to update Flavor DNA."
            }
        }
    }

    fun exportData(profile: UserProfile?, userReviews: List<DishReview>) {
        viewModelScope.launch {
            _exportedJson.value = repository.exportUserDataJson(profile, userReviews)
        }
    }

    fun deleteAccountData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteAllUserData()
            res.onSuccess {
                _feedbackMessage.value = "Your profile and reviews have been deleted."
                onDeleted()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to delete user data."
            }
        }
    }

    companion object {
        private const val TAG = "ProfileStudioVM"

        fun provideFactory(
            repository: CrackOrWackRepository,
            aiService: GeminiAiService
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ProfileStudioViewModel(repository, aiService)
            }
        }
    }
}
