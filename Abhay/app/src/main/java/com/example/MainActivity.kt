package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AgroTtsManager
import com.example.core.configureAppCheck
import com.example.data.ai.AgroAiRepository
import com.example.data.local.AgroDatabase
import com.example.data.local.FarmGuideRepository
import com.example.data.local.LanguagePreferences
import com.example.data.local.LocalAgroRepository
import com.example.data.model.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.DoctorScreen
import com.example.ui.screens.HistoryGuideScreen
import com.example.ui.screens.VoiceCompanionScreen
import com.example.ui.theme.AgroVisionTheme
import com.example.ui.viewmodel.DoctorViewModel
import com.example.ui.viewmodel.HistoryGuideViewModel
import com.example.ui.viewmodel.VoiceViewModel
import kotlinx.coroutines.launch

private const val ROUTE_DOCTOR = "doctor"
private const val ROUTE_VOICE = "voice"
private const val ROUTE_GUIDE = "guide"

private data class NavTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val db = AgroDatabase.getInstance(this)
        val localRepo = LocalAgroRepository(db.leafScanDao(), db.chatMessageDao())
        val guideRepo = FarmGuideRepository(this)
        val aiRepo = AgroAiRepository()
        val langPrefs = LanguagePreferences(this)

        setContent {
            AgroVisionTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AgroVisionApp(
                        application = application,
                        aiRepo = aiRepo,
                        localRepo = localRepo,
                        guideRepo = guideRepo,
                        langPrefs = langPrefs
                    )
                }
            }
        }
    }
}

@Composable
private fun AgroVisionApp(
    application: android.app.Application,
    aiRepo: AgroAiRepository,
    localRepo: LocalAgroRepository,
    guideRepo: FarmGuideRepository,
    langPrefs: LanguagePreferences
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ttsManager = remember { AgroTtsManager(application) }

    DisposableEffect(Unit) {
        onDispose { ttsManager.release() }
    }

    val ttsNotice by ttsManager.notice.collectAsStateWithLifecycle()
    val speakingId by ttsManager.speakingId.collectAsStateWithLifecycle()

    LaunchedEffect(ttsNotice) {
        ttsNotice?.let {
            snackbarHostState.showSnackbar(it)
            ttsManager.clearNotice()
        }
    }

    val language by langPrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val strings = remember(language) { stringsFor(language) }

    val doctorViewModel: DoctorViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    DoctorViewModel(application, aiRepo, localRepo) as T
            }
        }
    )

    val voiceViewModel: VoiceViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    VoiceViewModel(aiRepo, localRepo) as T
            }
        }
    )

    val historyGuideViewModel: HistoryGuideViewModel = viewModel(
        factory = remember {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HistoryGuideViewModel(localRepo, guideRepo) as T
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DOCTOR

    val navTabs = remember {
        listOf(
            NavTab(ROUTE_DOCTOR, Icons.Filled.Eco, Icons.Outlined.Eco, "nav_doctor"),
            NavTab(ROUTE_VOICE, Icons.Filled.Mic, Icons.Outlined.Mic, "nav_voice"),
            NavTab(ROUTE_GUIDE, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_guide")
        )
    }

    fun tabLabel(route: String): String = when (route) {
        ROUTE_DOCTOR -> strings.tabDoctor
        ROUTE_VOICE -> strings.tabVoice
        else -> strings.tabGuide
    }

    fun navigateToTab(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val onSelectLanguage: (AppLanguage) -> Unit = { newLang ->
        scope.launch { langPrefs.setLanguage(newLang) }
    }

    val onSpeakText: (String, String) -> Unit = { text, id ->
        ttsManager.speak(text, language, id)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab.route)
                                    )
                                },
                                label = { Text(tabLabel(tab.route), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel(tab.route)
                                    )
                                },
                                label = { Text(tabLabel(tab.route), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DOCTOR
                    ) {
                        composable(ROUTE_DOCTOR) {
                            val stepState by doctorViewModel.stepState.collectAsStateWithLifecycle()
                            val recentScans by doctorViewModel.recentScans.collectAsStateWithLifecycle()

                            DoctorScreen(
                                language = language,
                                strings = strings,
                                stepState = stepState,
                                recentScans = recentScans,
                                speakingId = speakingId,
                                onSelectLanguage = onSelectLanguage,
                                onImagePicked = { uri -> doctorViewModel.analyzeSelectedUri(uri, language) },
                                onImageCaptured = { file -> doctorViewModel.analyzeCapturedFile(file, language) },
                                onRetryAnalysis = { path -> doctorViewModel.retryAnalysis(path, language) },
                                onSelectAnswer = doctorViewModel::selectAnswer,
                                onFarmerNoteChanged = doctorViewModel::updateFarmerNote,
                                onSubmitDiagnosis = { doctorViewModel.submitAnswersForDiagnosis(language) },
                                onOpenSavedScan = doctorViewModel::openSavedReport,
                                onNewScan = doctorViewModel::resetToPhotoSelection,
                                onSpeakText = onSpeakText
                            )
                        }

                        composable(ROUTE_VOICE) {
                            val selectedTopic by voiceViewModel.selectedTopic.collectAsStateWithLifecycle()
                            val messages by voiceViewModel.messages.collectAsStateWithLifecycle()
                            val streamingReply by voiceViewModel.streamingReply.collectAsStateWithLifecycle()
                            val isLoading by voiceViewModel.isLoading.collectAsStateWithLifecycle()
                            val errorMessage by voiceViewModel.error.collectAsStateWithLifecycle()

                            VoiceCompanionScreen(
                                language = language,
                                strings = strings,
                                selectedTopic = selectedTopic,
                                messages = messages,
                                streamingReply = streamingReply,
                                isLoading = isLoading,
                                errorMessage = errorMessage,
                                speakingId = speakingId,
                                onSelectLanguage = onSelectLanguage,
                                onSelectTopic = voiceViewModel::selectTopic,
                                onSendQuestion = { q, onDone ->
                                    voiceViewModel.sendQuestion(q, language, onDone)
                                },
                                onClearChat = voiceViewModel::clearChat,
                                onClearError = voiceViewModel::clearError,
                                onSpeakText = onSpeakText
                            )
                        }

                        composable(ROUTE_GUIDE) {
                            val savedScans by historyGuideViewModel.savedScans.collectAsStateWithLifecycle()
                            val guideArticles by historyGuideViewModel.guideArticles.collectAsStateWithLifecycle()
                            val selectedCategory by historyGuideViewModel.selectedCategory.collectAsStateWithLifecycle()

                            HistoryGuideScreen(
                                language = language,
                                strings = strings,
                                savedScans = savedScans,
                                guideArticles = guideArticles,
                                selectedCategory = selectedCategory,
                                speakingId = speakingId,
                                onSelectLanguage = onSelectLanguage,
                                onSelectCategory = historyGuideViewModel::selectCategory,
                                onDeleteScan = historyGuideViewModel::deleteScan,
                                onSpeakText = onSpeakText
                            )
                        }
                    }
                }
            }
        }
    }
}
