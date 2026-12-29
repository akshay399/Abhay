package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AgroAiRepository
import com.example.data.local.ImageStorageHelper
import com.example.data.local.LocalAgroRepository
import com.example.data.model.AppLanguage
import com.example.data.model.DiagnosisStepState
import com.example.data.model.LeafScan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "DoctorViewModel"

class DoctorViewModel(
    application: Application,
    private val aiRepository: AgroAiRepository,
    private val localRepository: LocalAgroRepository
) : AndroidViewModel(application) {

    private val _stepState = MutableStateFlow<DiagnosisStepState>(DiagnosisStepState.SelectPhoto)
    val stepState: StateFlow<DiagnosisStepState> = _stepState.asStateFlow()

    val recentScans: StateFlow<List<LeafScan>> = localRepository.allScans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun analyzeSelectedUri(uri: Uri, language: AppLanguage) {
        viewModelScope.launch {
            try {
                val savedPath = ImageStorageHelper.saveResizedCopyFromUri(getApplication(), uri)
                runInitialQuestionAnalysis(savedPath, language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process gallery image", e)
                _stepState.value = DiagnosisStepState.Error(
                    e.localizedMessage ?: "Could not open the selected photo."
                )
            }
        }
    }

    fun analyzeCapturedFile(file: File, language: AppLanguage) {
        viewModelScope.launch {
            try {
                val savedPath = ImageStorageHelper.saveResizedCopyFromFile(getApplication(), file)
                runInitialQuestionAnalysis(savedPath, language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process camera photo", e)
                _stepState.value = DiagnosisStepState.Error(
                    e.localizedMessage ?: "Could not open the captured photo."
                )
            }
        }
    }

    fun retryAnalysis(imagePath: String, language: AppLanguage) {
        viewModelScope.launch {
            runInitialQuestionAnalysis(imagePath, language)
        }
    }

    private suspend fun runInitialQuestionAnalysis(imagePath: String, language: AppLanguage) {
        _stepState.value = DiagnosisStepState.AnalyzingQuestions(imagePath)
        try {
            val bitmap = ImageStorageHelper.loadBitmapFromPath(imagePath)
                ?: throw IllegalStateException("Leaf image could not be loaded.")
            val result = aiRepository.analyzeLeafForQuestions(bitmap, language)
            _stepState.value = DiagnosisStepState.AnswerQuestions(
                imagePath = imagePath,
                cropGuess = result.cropGuess,
                visualSummary = result.visualSummary,
                questions = result.questions
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Initial leaf analysis timed out", e)
            _stepState.value = DiagnosisStepState.Error(
                "Analysis timed out. Please check your connection and try again.",
                imagePath = imagePath
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Initial leaf analysis failed", e)
            _stepState.value = DiagnosisStepState.Error(
                e.localizedMessage ?: "Could not analyze the leaf photo.",
                imagePath = imagePath
            )
        }
    }

    fun selectAnswer(questionId: String, option: String) {
        val current = _stepState.value as? DiagnosisStepState.AnswerQuestions ?: return
        val updated = current.questions.map { q ->
            if (q.id == questionId) q.copy(selectedOption = option) else q
        }
        _stepState.value = current.copy(questions = updated)
    }

    fun updateFarmerNote(note: String) {
        val current = _stepState.value as? DiagnosisStepState.AnswerQuestions ?: return
        _stepState.value = current.copy(farmerNote = note)
    }

    fun submitAnswersForDiagnosis(language: AppLanguage) {
        val current = _stepState.value as? DiagnosisStepState.AnswerQuestions ?: return
        viewModelScope.launch {
            _stepState.value = DiagnosisStepState.GeneratingDiagnosis(current.imagePath)
            try {
                val bitmap = ImageStorageHelper.loadBitmapFromPath(current.imagePath)
                    ?: throw IllegalStateException("Leaf image could not be loaded.")
                val report = aiRepository.finalizeDiagnosis(
                    bitmap = bitmap,
                    imagePath = current.imagePath,
                    language = language,
                    cropGuess = current.cropGuess,
                    answeredQuestions = current.questions,
                    farmerNote = current.farmerNote
                )
                val id = localRepository.saveScan(report)
                _stepState.value = DiagnosisStepState.DiagnosisReady(report.copy(id = id))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Final diagnosis timed out", e)
                _stepState.value = DiagnosisStepState.Error(
                    "Diagnosis timed out. Please try again.",
                    imagePath = current.imagePath
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Final diagnosis failed", e)
                _stepState.value = DiagnosisStepState.Error(
                    e.localizedMessage ?: "Could not generate the final diagnosis.",
                    imagePath = current.imagePath
                )
            }
        }
    }

    fun openSavedReport(scan: LeafScan) {
        _stepState.value = DiagnosisStepState.DiagnosisReady(scan)
    }

    fun resetToPhotoSelection() {
        _stepState.value = DiagnosisStepState.SelectPhoto
    }
}
