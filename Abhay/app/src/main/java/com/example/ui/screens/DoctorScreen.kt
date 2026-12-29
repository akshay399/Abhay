package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ImageStorageHelper
import com.example.data.model.AppLanguage
import com.example.data.model.DiagnosisStepState
import com.example.data.model.LeafScan
import com.example.ui.components.DiagnosisReportCard
import com.example.ui.components.DiagnosisStepBar
import com.example.ui.components.LanguageSwitcherRow
import com.example.ui.components.buildSpeechSummary
import com.example.ui.i18n.AgroStrings
import com.example.ui.theme.HealthyGreenLight
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoctorScreen(
    language: AppLanguage,
    strings: AgroStrings,
    stepState: DiagnosisStepState,
    recentScans: List<LeafScan>,
    speakingId: String?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onImagePicked: (android.net.Uri) -> Unit,
    onImageCaptured: (File) -> Unit,
    onRetryAnalysis: (String) -> Unit,
    onSelectAnswer: (String, String) -> Unit,
    onFarmerNoteChanged: (String) -> Unit,
    onSubmitDiagnosis: () -> Unit,
    onOpenSavedScan: (LeafScan) -> Unit,
    onNewScan: () -> Unit,
    onSpeakText: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            permissionMessage = null
            onImagePicked(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            permissionMessage = null
            onImageCaptured(file)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = ImageStorageHelper.createCameraTempFile(context)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            cameraLauncher.launch(uri)
        } else {
            permissionMessage = strings.cameraPermissionDenied
        }
    }

    fun launchCameraFlow() {
        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCamera) {
            val file = ImageStorageHelper.createCameraTempFile(context)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            cameraLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGalleryFlow() {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val currentStepIndex = when (stepState) {
        DiagnosisStepState.SelectPhoto,
        is DiagnosisStepState.AnalyzingQuestions -> 0
        is DiagnosisStepState.AnswerQuestions,
        is DiagnosisStepState.GeneratingDiagnosis -> 1
        is DiagnosisStepState.DiagnosisReady -> 2
        is DiagnosisStepState.Error -> 0
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App Identity Header + Language Switcher
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Eco,
                                    contentDescription = strings.appTitle,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = strings.appTagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    LanguageSwitcherRow(
                        selected = language,
                        onSelect = onSelectLanguage,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Hero Smart Farm Banner (shown on entry screen for warm exhibition feel)
            if (stepState is DiagnosisStepState.SelectPhoto) {
                item {
                    val heroPreview = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hero_smart_farm)
                    } else null
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 8.5f)
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_hero_smart_farm,
                            contentDescription = strings.appTagline,
                            placeholder = heroPreview,
                            error = heroPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0xCC0D2E14)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                            ) {
                                Text(
                                    text = "AI • 2-Step Diagnosis",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.doctorCardTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
                item {
                    DiagnosisStepBar(currentStep = currentStepIndex, strings = strings)
                }
            }

            // Permission notice
            if (permissionMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = permissionMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Main Interactive 2-Step State Card
            item {
                AnimatedContent(
                    targetState = stepState,
                    label = "doctor_step_content"
                ) { state ->
                    when (state) {
                        DiagnosisStepState.SelectPhoto -> {
                            SelectLeafPhotoCard(
                                strings = strings,
                                onTakePhoto = ::launchCameraFlow,
                                onPickGallery = ::launchGalleryFlow
                            )
                        }

                        is DiagnosisStepState.AnalyzingQuestions -> {
                            ProcessingLeafCard(
                                imagePath = state.imagePath,
                                message = strings.analyzingLeaf
                            )
                        }

                        is DiagnosisStepState.AnswerQuestions -> {
                            FollowUpQuestionsCard(
                                state = state,
                                strings = strings,
                                onSelectAnswer = onSelectAnswer,
                                onNoteChanged = onFarmerNoteChanged,
                                onSubmit = onSubmitDiagnosis,
                                onReset = onNewScan
                            )
                        }

                        is DiagnosisStepState.GeneratingDiagnosis -> {
                            ProcessingLeafCard(
                                imagePath = state.imagePath,
                                message = strings.generatingDiagnosis
                            )
                        }

                        is DiagnosisStepState.DiagnosisReady -> {
                            val reportId = "scan_${state.report.id}_${state.report.timestamp}"
                            DiagnosisReportCard(
                                report = state.report,
                                language = language,
                                strings = strings,
                                isSpeaking = speakingId == reportId,
                                onToggleSpeak = {
                                    onSpeakText(buildSpeechSummary(state.report, strings), reportId)
                                },
                                primaryActionLabel = strings.newScan,
                                onPrimaryAction = onNewScan
                            )
                        }

                        is DiagnosisStepState.Error -> {
                            DoctorErrorCard(
                                message = state.message,
                                strings = strings,
                                canRetry = !state.imagePath.isNullOrBlank(),
                                onRetry = {
                                    state.imagePath?.let(onRetryAnalysis)
                                },
                                onNewScan = onNewScan
                            )
                        }
                    }
                }
            }

            // Recent saved scans strip
            if (stepState is DiagnosisStepState.SelectPhoto && recentScans.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.recentScansTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentScans.take(5), key = { it.id }) { scan ->
                                RecentScanMiniCard(
                                    scan = scan,
                                    onClick = { onOpenSavedScan(scan) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SelectLeafPhotoCard(
    strings: AgroStrings,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit
) {
    val guidePreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_leaf_scan_guide)
    } else null

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AsyncImage(
                model = R.drawable.img_leaf_scan_guide,
                contentDescription = strings.scanGuideTip,
                placeholder = guidePreview,
                error = guidePreview,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onPickGallery)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.doctorCardSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("take_photo_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.takePhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onPickGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("pick_gallery_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.pickGallery, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.TipsAndUpdates,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.scanGuideTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun ProcessingLeafCard(
    imagePath: String,
    message: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (imagePath.isNotBlank() && File(imagePath).exists()) {
                AsyncImage(
                    model = File(imagePath),
                    contentDescription = message,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.height(20.dp))
            }
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FollowUpQuestionsCard(
    state: DiagnosisStepState.AnswerQuestions,
    strings: AgroStrings,
    onSelectAnswer: (String, String) -> Unit,
    onNoteChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onReset: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.imagePath.isNotBlank() && File(state.imagePath).exists()) {
                AsyncImage(
                    model = File(state.imagePath),
                    contentDescription = state.cropGuess,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = state.cropGuess,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (state.visualSummary.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = state.visualSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            Column {
                Text(
                    text = strings.followUpTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.followUpSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            state.questions.forEachIndexed { idx, q ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "${idx + 1}. ${q.question}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            q.options.forEach { option ->
                                val selected = q.selectedOption == option
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectAnswer(q.id, option) },
                                    label = { Text(option) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("qa_option_${q.id}")
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.farmerNote,
                onValueChange = onNoteChanged,
                label = { Text(strings.extraNoteLabel) },
                placeholder = { Text(strings.extraNotePlaceholder) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farmer_note_input"),
                shape = RoundedCornerShape(16.dp),
                minLines = 2,
                maxLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("reset_scan_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(strings.newScan)
                }
                Button(
                    onClick = onSubmit,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("submit_diagnosis_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(strings.getAccurateSolution, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DoctorErrorCard(
    message: String,
    strings: AgroStrings,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onNewScan: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (canRetry) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.height(48.dp).testTag("retry_diagnosis_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.retry)
                    }
                }
                OutlinedButton(
                    onClick = onNewScan,
                    modifier = Modifier.height(48.dp).testTag("error_new_scan_button")
                ) {
                    Text(strings.newScan)
                }
            }
        }
    }
}

@Composable
private fun RecentScanMiniCard(
    scan: LeafScan,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onClick)
            .testTag("recent_scan_card_${scan.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            if (scan.imagePath.isNotBlank() && File(scan.imagePath).exists()) {
                AsyncImage(
                    model = File(scan.imagePath),
                    contentDescription = scan.diseaseName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (scan.isHealthy) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (scan.isHealthy) HealthyGreenLight else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = scan.cropName.ifBlank { "Crop" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = scan.diseaseName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
