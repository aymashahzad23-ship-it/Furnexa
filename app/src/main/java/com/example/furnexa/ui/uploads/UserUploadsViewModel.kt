package com.example.furnexa.ui.uploads

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.furnexa.data.AnalyzeRoomResponse
import com.example.furnexa.data.RecommendationApiService
import com.example.furnexa.data.UserUpload
import com.example.furnexa.data.UserUploadsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class UploadUiState {
    object Idle : UploadUiState()
    object Uploading : UploadUiState()
    data class Success(val imageUrl: String, val message: String) : UploadUiState()
    data class Error(val message: String) : UploadUiState()
}

class UserUploadsViewModel(
    private val repository: UserUploadsRepository = UserUploadsRepository()
) : ViewModel() {

    private val apiService = RecommendationApiService()

    private val _uiState = MutableStateFlow<UploadUiState>(UploadUiState.Idle)
    val uiState: StateFlow<UploadUiState> = _uiState.asStateFlow()

    private val _userUploads = MutableStateFlow<List<UserUpload>>(emptyList())
    val userUploads: StateFlow<List<UserUpload>> = _userUploads.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _analysisResult = MutableStateFlow<AnalyzeRoomResponse?>(null)
    val analysisResult: StateFlow<AnalyzeRoomResponse?> = _analysisResult.asStateFlow()

    fun uploadImage(context: Context, userId: String, imageType: String, uri: Uri) {
        viewModelScope.launch {
            _uiState.value = UploadUiState.Uploading
            repository.uploadImage(context, userId, imageType, uri)
                .onSuccess { url ->
                    _uiState.value =
                        UploadUiState.Success(url, "$imageType image uploaded successfully!")
                    loadUserUploads(userId)
                }
                .onFailure { err ->
                    _uiState.value =
                        UploadUiState.Error(err.localizedMessage ?: "Failed to upload image.")
                }
        }
    }

    fun loadUserUploads(userId: String) {
        viewModelScope.launch {
            repository.getUserUploads(userId).onSuccess { list ->
                _userUploads.value = list
            }
        }
    }

    fun analyzeRoom(imageUrl: String, onSuccess: (AnalyzeRoomResponse) -> Unit) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            apiService.analyzeRoom(imageUrl).fold(
                onSuccess = { res ->
                    _analysisResult.value = res
                    _isAnalyzing.value = false
                    onSuccess(res)
                },
                onFailure = { err ->
                    _isAnalyzing.value = false
                    _uiState.value =
                        UploadUiState.Error(err.localizedMessage ?: "AI room analysis failed.")
                }
            )
        }
    }

    fun resetState() {
        _uiState.value = UploadUiState.Idle
    }
}
