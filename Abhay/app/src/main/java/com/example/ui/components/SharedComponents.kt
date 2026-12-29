package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleanHands
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.model.LeafScan
import com.example.data.model.SeverityLevel
import com.example.ui.i18n.AgroStrings
import com.example.ui.theme.HealthyGreenLight
import com.example.ui.theme.SeverityModerateLight
import java.io.File

@Composable
fun LanguageSwitcherRow(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLanguage.entries.forEach { lang ->
                val isSelected = lang == selected
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    label = "lang_bg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "lang_fg"
                )
                Surface(
                    onClick = { onSelect(lang) },
                    shape = RoundedCornerShape(24.dp),
                    color = bg,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lang_chip_${lang.code}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lang.nativeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosisStepBar(
    currentStep: Int,
    strings: AgroStrings,
    modifier: Modifier = Modifier
) {
    val labels = listOf(strings.stepPhoto, strings.stepQuestions, strings.stepSolution)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val active = index <= currentStep
            val isCurrent = index == currentStep
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (index < labels.lastIndex) Modifier.weight(1f) else Modifier
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        active -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.onPrimary
                                active -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (index < labels.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        thickness = 2.dp,
                        color = if (index < currentStep) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DiagnosisReportCard(
    report: LeafScan,
    language: AppLanguage,
    strings: AgroStrings,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val statusColor = when {
        report.isHealthy -> HealthyGreenLight
        report.severity == SeverityLevel.SEVERE -> MaterialTheme.colorScheme.error
        report.severity == SeverityLevel.MODERATE -> SeverityModerateLight
        else -> MaterialTheme.colorScheme.secondary
    }
    val statusContainer = when {
        report.isHealthy -> MaterialTheme.colorScheme.primaryContainer
        report.severity == SeverityLevel.SEVERE -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (report.imagePath.isNotBlank() && File(report.imagePath).exists()) {
                AsyncImage(
                    model = File(report.imagePath),
                    contentDescription = report.cropName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(16.dp))
                )
                Spacer(Modifier.height(14.dp))
            }

            // Status Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = statusContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (report.isHealthy) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (report.isHealthy) strings.healthyPlant else strings.diseaseDetected,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = report.diseaseName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (report.cropName.isNotBlank()) {
                            Text(
                                text = report.cropName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusColor
                    ) {
                        Text(
                            text = report.severity.label(language),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Confidence Meter + Speak Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.confidenceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${report.confidencePercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (report.confidencePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = statusColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }

                FilledTonalButton(
                    onClick = onToggleSpeak,
                    modifier = Modifier.testTag("diagnosis_listen_button"),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isSpeaking) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isSpeaking) strings.stopListening else strings.listen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isSpeaking) strings.stopListening else strings.listen)
                }
            }

            if (report.symptoms.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                ReportSectionBlock(
                    title = strings.symptomsTitle,
                    icon = Icons.Filled.Search,
                    accentColor = MaterialTheme.colorScheme.primary,
                    items = report.symptoms
                )
            }

            if (report.recommendedTreatment.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                ReportSectionBlock(
                    title = strings.treatmentTitle,
                    icon = Icons.Filled.LocalHospital,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    items = report.recommendedTreatment
                )
            }

            if (report.homeRemedies.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                ReportSectionBlock(
                    title = strings.remediesTitle,
                    icon = Icons.Filled.Eco,
                    accentColor = HealthyGreenLight,
                    items = report.homeRemedies
                )
            }

            if (report.causes.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                ReportSectionBlock(
                    title = strings.causesTitle,
                    icon = Icons.Filled.Info,
                    accentColor = SeverityModerateLight,
                    items = report.causes
                )
            }

            if (report.preventionTips.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                ReportSectionBlock(
                    title = strings.preventionTitle,
                    icon = Icons.Filled.CleanHands,
                    accentColor = MaterialTheme.colorScheme.primary,
                    items = report.preventionTips
                )
            }

            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("diagnosis_primary_action"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Healing, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(primaryActionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ReportSectionBlock(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    items: List<String>
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(8.dp))
            items.forEach { line ->
                Row(
                    modifier = Modifier.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

fun buildSpeechSummary(report: LeafScan, strings: AgroStrings): String = buildString {
    append(if (report.isHealthy) strings.healthyPlant else strings.diseaseDetected)
    append(". ")
    append(report.diseaseName)
    append(". ")
    if (report.symptoms.isNotEmpty()) {
        append(strings.symptomsTitle)
        append(": ")
        append(report.symptoms.joinToString(". "))
        append(". ")
    }
    if (report.recommendedTreatment.isNotEmpty()) {
        append(strings.treatmentTitle)
        append(": ")
        append(report.recommendedTreatment.joinToString(". "))
        append(". ")
    }
    if (report.homeRemedies.isNotEmpty()) {
        append(strings.remediesTitle)
        append(": ")
        append(report.homeRemedies.joinToString(". "))
    }
}
