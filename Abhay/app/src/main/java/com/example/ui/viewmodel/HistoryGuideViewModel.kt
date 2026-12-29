package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FarmGuideRepository
import com.example.data.local.ImageStorageHelper
import com.example.data.local.LocalAgroRepository
import com.example.data.model.GuideArticle
import com.example.data.model.GuideCategory
import com.example.data.model.LeafScan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryGuideViewModel(
    private val localRepository: LocalAgroRepository,
    private val guideRepository: FarmGuideRepository
) : ViewModel() {

    val savedScans: StateFlow<List<LeafScan>> = localRepository.allScans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _guideArticles = MutableStateFlow<List<GuideArticle>>(emptyList())
    val guideArticles: StateFlow<List<GuideArticle>> = _guideArticles.asStateFlow()

    private val _selectedCategory = MutableStateFlow(GuideCategory.ALL)
    val selectedCategory: StateFlow<GuideCategory> = _selectedCategory.asStateFlow()

    init {
        viewModelScope.launch {
            _guideArticles.value = guideRepository.loadGuideArticles()
        }
    }

    fun selectCategory(category: GuideCategory) {
        _selectedCategory.value = category
    }

    fun deleteScan(scan: LeafScan) {
        viewModelScope.launch {
            localRepository.deleteScan(scan.id)
            ImageStorageHelper.deleteFileQuietly(scan.imagePath)
        }
    }
}
