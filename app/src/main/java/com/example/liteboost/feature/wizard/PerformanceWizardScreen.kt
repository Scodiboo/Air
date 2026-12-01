package com.example.liteboost.feature.wizard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.liteboost.core.model.AnimationScaleSnapshot
import com.example.liteboost.core.model.DataSaverState
import com.example.liteboost.core.model.LiteAppRecommendation
import com.example.liteboost.core.model.LiveWallpaperState
import com.example.liteboost.core.model.StepVerificationState
import com.example.liteboost.core.model.WizardStepId
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

@Composable
fun PerformanceWizardScreen(
    uiState: PerformanceWizardUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onGoToStep: (Int) -> Unit,
    onPreviousStep: () -> Unit,
    onSkipStep: () -> Unit,
    onNextStep: () -> Unit,
    onResetProgress: () -> Unit,
    onOpenDeveloperOrAbout: () -> Unit,
    onOpenDataSaver: () -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenLiteAppStore: (String) -> Unit,
    onDismissIntentNotice: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("wizard_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.wizard_btn_previous)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.wizard_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(
                                    R.string.wizard_step_counter,
                                    uiState.currentStepIndex + 1,
                                    uiState.totalSteps
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("wizard_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.dashboard_scan_now)
                            )
                        }
                        TextButton(
                            onClick = onResetProgress,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_reset_button")
                        ) {
                            Text(stringResource(R.string.wizard_btn_reset))
                        }
                    }
                }

                item(key = "progress") {
                    WizardProgressBar(
                        currentStepIndex = uiState.currentStepIndex,
                        stepVerifications = uiState.stepVerifications,
                        onSelectStep = onGoToStep
                    )
                }

                item(key = "honesty_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shield_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.wizard_honesty_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.intentNotice?.let { notice ->
                    item(key = "intent_notice") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = AmberContainer,
                            border = BorderStroke(1.dp, AmberWarning)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberOnContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissIntentNotice,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        tint = AmberOnContainer
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "step_card") {
                    val readings = uiState.readings
                    if (uiState.isLoading && readings == null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (readings != null) {
                        when (uiState.currentStep) {
                            WizardStepId.ANIMATION_SCALES -> AnimationScalesStepCard(
                                snapshot = readings.animations,
                                verification = uiState.currentStepVerification,
                                onOpenSettings = onOpenDeveloperOrAbout
                            )
                            WizardStepId.DATA_SAVER -> DataSaverStepCard(
                                status = readings.dataSaver,
                                verification = uiState.currentStepVerification,
                                onOpenSettings = onOpenDataSaver
                            )
                            WizardStepId.LIVE_WALLPAPER -> LiveWallpaperStepCard(
                                state = readings.liveWallpaper,
                                verification = uiState.currentStepVerification,
                                onOpenSettings = onOpenWallpaperPicker
                            )
                            WizardStepId.LITE_APPS -> LiteAppsStepCard(
                                recommendations = readings.liteRecommendations,
                                verification = uiState.currentStepVerification,
                                onOpenStore = onOpenLiteAppStore
                            )
                        }
                    }
                }

                item(key = "footer_nav") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.currentStepIndex > 0) {
                            OutlinedButton(
                                onClick = onPreviousStep,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("wizard_prev_button")
                            ) {
                                Text(stringResource(R.string.wizard_btn_previous))
                            }
                        }

                        OutlinedButton(
                            onClick = onSkipStep,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wizard_skip_button")
                        ) {
                            Text(stringResource(R.string.wizard_btn_skip))
                        }

                        val isLastStep = uiState.currentStepIndex >= uiState.totalSteps - 1
                        Button(
                            onClick = {
                                if (isLastStep) onBack() else onNextStep()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wizard_next_button")
                        ) {
                            Text(
                                if (isLastStep) "Done"
                                else stringResource(R.string.wizard_btn_next)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardProgressBar(
    currentStepIndex: Int,
    stepVerifications: Map<WizardStepId, StepVerificationState>,
    onSelectStep: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            LinearProgressIndicator(
                progress = { (currentStepIndex + 1).toFloat() / WizardStepId.entries.size.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WizardStepId.entries.forEachIndexed { index, step ->
                    val verification = stepVerifications[step] ?: StepVerificationState.NOT_EVALUATED
                    val selected = index == currentStepIndex
                    val chipBg = when {
                        selected -> MaterialTheme.colorScheme.primaryContainer
                        verification == StepVerificationState.CHANGED_VERIFIED -> EmeraldContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val chipBorder = when {
                        selected -> MaterialTheme.colorScheme.primary
                        verification == StepVerificationState.CHANGED_VERIFIED -> EmeraldPrimary
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Surface(
                        onClick = { onSelectStep(index) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wizard_step_pill_${index + 1}"),
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        border = BorderStroke(1.dp, chipBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (verification == StepVerificationState.CHANGED_VERIFIED ||
                                verification == StepVerificationState.ALREADY_RECOMMENDED
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EmeraldOnContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationStatusBadge(verification: StepVerificationState) {
    val (label, bg, fg) = when (verification) {
        StepVerificationState.CHANGED_VERIFIED -> Triple(
            stringResource(R.string.wizard_status_changed),
            EmeraldContainer,
            EmeraldOnContainer
        )
        StepVerificationState.ALREADY_RECOMMENDED -> Triple(
            stringResource(R.string.wizard_status_already_set),
            CyanContainer,
            CyanOnContainer
        )
        StepVerificationState.NOT_CHANGED_YET -> Triple(
            stringResource(R.string.wizard_status_not_changed),
            AmberContainer,
            AmberOnContainer
        )
        StepVerificationState.SKIPPED -> Triple(
            stringResource(R.string.wizard_status_skipped),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        StepVerificationState.NOT_EVALUATED -> return
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = Modifier.testTag("wizard_verification_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (verification == StepVerificationState.CHANGED_VERIFIED ||
                verification == StepVerificationState.ALREADY_RECOMMENDED
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
private fun AnimationScalesStepCard(
    snapshot: AnimationScaleSnapshot,
    verification: StepVerificationState,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.wizard_step1_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            VerificationStatusBadge(verification = verification)
            Text(
                text = stringResource(R.string.wizard_step1_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScaleRow("Window animation scale", snapshot.windowScale)
                    ScaleRow("Transition animation scale", snapshot.transitionScale)
                    ScaleRow("Animator duration scale", snapshot.animatorScale)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.wizard_step1_recommend),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (!snapshot.devOptionsEnabled) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = AmberContainer,
                    border = BorderStroke(1.dp, AmberWarning)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wizard_step1_dev_off_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberOnContainer
                        )
                        Text(
                            text = stringResource(R.string.wizard_step1_dev_off_steps),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer
                        )
                    }
                }
            }

            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wizard_step1_action"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (snapshot.devOptionsEnabled) {
                        stringResource(R.string.wizard_step1_open_dev)
                    } else {
                        stringResource(R.string.wizard_step1_open_about)
                    }
                )
            }
        }
    }
}

@Composable
private fun ScaleRow(label: String, value: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val formatted = if (value <= 0f) "Off (0x)" else String.format(Locale.US, "%.1fx", value)
        Text(
            text = formatted,
            style = MaterialTheme.typography.labelLarge,
            color = if (value <= 0.5f) EmeraldOnContainer else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DataSaverStepCard(
    status: DataSaverState,
    verification: StepVerificationState,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.wizard_step2_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            VerificationStatusBadge(verification = verification)
            Text(
                text = stringResource(R.string.wizard_step2_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val statusLabel = when (status) {
                DataSaverState.ENABLED -> stringResource(R.string.wizard_step2_status_enabled)
                DataSaverState.WHITELISTED -> stringResource(R.string.wizard_step2_status_whitelisted)
                DataSaverState.DISABLED -> stringResource(R.string.wizard_step2_status_disabled)
                DataSaverState.UNAVAILABLE -> stringResource(R.string.wizard_step2_status_unknown)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wizard_step2_action")
            ) {
                Text(stringResource(R.string.wizard_step2_open))
            }
        }
    }
}

@Composable
private fun LiveWallpaperStepCard(
    state: LiveWallpaperState,
    verification: StepVerificationState,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.wizard_step3_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            VerificationStatusBadge(verification = verification)
            Text(
                text = stringResource(R.string.wizard_step3_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val statusText = if (state.isLiveWallpaperActive) {
                stringResource(
                    R.string.wizard_step3_live_detected,
                    state.serviceName ?: "Live Wallpaper"
                )
            } else {
                stringResource(R.string.wizard_step3_static_detected)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wizard_step3_action")
            ) {
                Text(stringResource(R.string.wizard_step3_open))
            }
        }
    }
}

@Composable
private fun LiteAppsStepCard(
    recommendations: List<LiteAppRecommendation>,
    verification: StepVerificationState,
    onOpenStore: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.wizard_step4_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            VerificationStatusBadge(verification = verification)
            Text(
                text = stringResource(R.string.wizard_step4_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (recommendations.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = stringResource(R.string.wizard_step4_none_installed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recommendations.forEach { rec ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${rec.heavyAppName} -> ${rec.liteAppName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = rec.litePackage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (rec.liteInstalled) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = EmeraldContainer
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.wizard_step4_lite_installed,
                                                rec.liteAppName
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldOnContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = { onOpenStore(rec.litePackage) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("wizard_lite_${rec.litePackage}")
                                    ) {
                                        Text(
                                            stringResource(
                                                R.string.wizard_step4_install_lite,
                                                rec.liteAppName
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
