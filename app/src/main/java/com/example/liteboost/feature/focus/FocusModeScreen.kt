package com.example.liteboost.feature.focus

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.liteboost.core.model.BatteryChargeState
import com.example.liteboost.core.model.FocusTelemetrySnapshotPair
import com.example.liteboost.core.util.ByteFormatter
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

@Composable
fun FocusModeScreen(
    uiState: FocusModeUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onShowDndExplanation: (Boolean) -> Unit,
    onOpenDndPolicySettings: () -> Unit,
    onToggleDnd: () -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onToggleRecentAppsReviewed: () -> Unit,
    onOpenWizard: () -> Unit,
    onToggleBatteryChecked: () -> Unit,
    onShowGamePicker: (Boolean) -> Unit,
    onGameSearchChanged: (String) -> Unit,
    onSelectGame: (String) -> Unit,
    onLaunchSelectedGame: () -> Unit,
    onEndFocusMode: () -> Unit,
    onDismissIntentNotice: () -> Unit,
    onDismissSessionEndedNotice: () -> Unit,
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
                                .testTag("focus_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.focus_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.focus_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("focus_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.dashboard_scan_now)
                            )
                        }
                    }
                }

                item(key = "progress") {
                    val completed = uiState.checklist.completedStepsCount
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Checklist Progress",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "$completed / 5",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { completed / 5f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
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
                                text = stringResource(R.string.focus_honesty_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.sessionEndedNotice?.let { msg ->
                    item(key = "session_ended") {
                        NoticeBanner(
                            message = msg,
                            isWarning = false,
                            onDismiss = onDismissSessionEndedNotice
                        )
                    }
                }

                uiState.intentNotice?.let { notice ->
                    item(key = "intent_notice") {
                        NoticeBanner(
                            message = notice,
                            isWarning = true,
                            onDismiss = onDismissIntentNotice
                        )
                    }
                }

                // Telemetry before/after card
                item(key = "telemetry") {
                    FocusTelemetryCard(pair = uiState.telemetryPair)
                }

                // Step 1: Turn on Do Not Disturb
                item(key = "step1_dnd") {
                    ChecklistStepCard(
                        title = stringResource(R.string.focus_step1_title),
                        description = stringResource(R.string.focus_step1_desc),
                        completed = uiState.checklist.dndActive,
                        onToggleCheck = null
                    ) {
                        if (!uiState.checklist.dndPolicyAccessGranted) {
                            OutlinedButton(
                                onClick = { onShowDndExplanation(true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("focus_dnd_grant_btn")
                            ) {
                                Text(stringResource(R.string.focus_dnd_grant_btn))
                            }
                        } else {
                            Button(
                                onClick = onToggleDnd,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("focus_dnd_toggle_btn")
                            ) {
                                Text(
                                    if (uiState.checklist.dndActive) {
                                        stringResource(R.string.focus_dnd_toggle_off)
                                    } else {
                                        stringResource(R.string.focus_dnd_toggle_on)
                                    }
                                )
                            }
                        }
                    }
                }

                // Step 2: Close heavy apps (guided via App Info)
                item(key = "step2_recent_apps") {
                    ChecklistStepCard(
                        title = stringResource(R.string.focus_step2_title),
                        description = stringResource(R.string.focus_step2_desc),
                        completed = uiState.checklist.recentAppsReviewed,
                        onToggleCheck = onToggleRecentAppsReviewed
                    ) {
                        if (!uiState.usageAccessGranted) {
                            Text(
                                text = stringResource(R.string.focus_step2_no_usage),
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberOnContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onOpenUsageAccessSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.apps_usage_grant))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (uiState.recentApps.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                uiState.recentApps.take(5).forEach { app ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = app.appName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val sub = if (uiState.usageAccessGranted && app.foregroundMoveCount7d > 0) {
                                                    "${app.foregroundMoveCount7d} foreground launches (7d)"
                                                } else {
                                                    app.packageName
                                                }
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = { onOpenAppInfo(app.packageName) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("focus_app_info_${app.packageName}")
                                            ) {
                                                Text("App Info")
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        OutlinedButton(
                            onClick = onToggleRecentAppsReviewed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("focus_step2_mark_btn")
                        ) {
                            Text(
                                if (uiState.checklist.recentAppsReviewed) "Reviewed ✓"
                                else stringResource(R.string.focus_step2_mark_done)
                            )
                        }
                    }
                }

                // Step 3: Lower animation scales (reuse wizard)
                item(key = "step3_animations") {
                    ChecklistStepCard(
                        title = stringResource(R.string.focus_step3_title),
                        description = stringResource(R.string.focus_step3_desc),
                        completed = uiState.checklist.animationScalesRecommended,
                        onToggleCheck = null
                    ) {
                        uiState.animationScales?.let { s ->
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Current: Window %.1fx • Transition %.1fx • Animator %.1fx",
                                    s.windowScale,
                                    s.transitionScale,
                                    s.animatorScale
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        OutlinedButton(
                            onClick = onOpenWizard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("focus_open_wizard_btn")
                        ) {
                            Text(stringResource(R.string.focus_step3_open_wizard))
                        }
                    }
                }

                // Step 4: Plug in or check battery
                item(key = "step4_battery") {
                    val battery = (uiState.telemetryPair.after ?: uiState.telemetryPair.before)?.battery
                    ChecklistStepCard(
                        title = stringResource(R.string.focus_step4_title),
                        description = stringResource(R.string.focus_step4_desc),
                        completed = uiState.checklist.batteryChecked,
                        onToggleCheck = onToggleBatteryChecked
                    ) {
                        if (battery != null) {
                            val chargingLabel = when (battery.chargeState) {
                                BatteryChargeState.CHARGING -> "Charging (${battery.pluggedSource})"
                                BatteryChargeState.FULL -> "Full (${battery.pluggedSource})"
                                else -> "On Battery"
                            }
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%d%% • %s • %.1f°C",
                                    battery.levelPercent,
                                    chargingLabel,
                                    battery.temperatureCelsius
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        OutlinedButton(
                            onClick = onToggleBatteryChecked,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("focus_step4_mark_btn")
                        ) {
                            Text(
                                if (uiState.checklist.batteryChecked) "Checked ✓"
                                else stringResource(R.string.focus_step4_mark_done)
                            )
                        }
                    }
                }

                // Step 5: Pick & launch game
                item(key = "step5_game") {
                    ChecklistStepCard(
                        title = stringResource(R.string.focus_step5_title),
                        description = stringResource(R.string.focus_step5_desc),
                        completed = uiState.checklist.gameLaunched,
                        onToggleCheck = null
                    ) {
                        val selected = uiState.selectedGame
                        Text(
                            text = if (selected != null) {
                                "Selected: ${selected.appName} (${selected.packageName})"
                            } else {
                                "No app or game selected yet"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onShowGamePicker(true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("focus_pick_game_btn")
                            ) {
                                Text(stringResource(R.string.focus_pick_game))
                            }
                            Button(
                                onClick = onLaunchSelectedGame,
                                enabled = selected != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("focus_launch_game_btn")
                            ) {
                                Text(stringResource(R.string.focus_launch_game))
                            }
                        }
                    }
                }

                item(key = "end_session") {
                    OutlinedButton(
                        onClick = onEndFocusMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(bottom = 16.dp)
                            .testTag("focus_end_session_btn")
                    ) {
                        Text(stringResource(R.string.focus_end_session))
                    }
                }
            }
        }
    }

    if (uiState.showDndExplanation) {
        AlertDialog(
            onDismissRequest = { onShowDndExplanation(false) },
            title = { Text(stringResource(R.string.focus_dnd_explain_title)) },
            text = { Text(stringResource(R.string.focus_dnd_explain_body)) },
            confirmButton = {
                Button(
                    onClick = onOpenDndPolicySettings,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("focus_dnd_explain_confirm")
                ) {
                    Text("Open DND Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onShowDndExplanation(false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (uiState.showGamePicker) {
        AlertDialog(
            onDismissRequest = { onShowGamePicker(false) },
            title = { Text(stringResource(R.string.focus_pick_game)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.gameSearchQuery,
                        onValueChange = onGameSearchChanged,
                        label = { Text("Search launchable apps") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = uiState.filteredGames,
                            key = { it.packageName }
                        ) { app ->
                            Surface(
                                onClick = { onSelectGame(app.packageName) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onShowGamePicker(false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun NoticeBanner(
    message: String,
    isWarning: Boolean,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isWarning) AmberContainer else EmeraldContainer,
        border = BorderStroke(1.dp, if (isWarning) AmberWarning else EmeraldPrimary)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (isWarning) AmberOnContainer else EmeraldOnContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss"
                )
            }
        }
    }
}

@Composable
private fun FocusTelemetryCard(pair: FocusTelemetrySnapshotPair) {
    val before = pair.before ?: return
    val after = pair.after
    val current = after ?: before
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.focus_telemetry_title),
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Free RAM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ByteFormatter.formatBytes(current.ram.availableBytes),
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (after != null) {
                        val delta = after.ram.availableBytes - before.ram.availableBytes
                        Text(
                            text = "Before ${ByteFormatter.formatBytes(before.ram.availableBytes)} (${ByteFormatter.formatSignedDeltaBytes(delta)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Battery Temp",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f°C", current.battery.temperatureCelsius),
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (after != null) {
                        val tempDelta = after.battery.temperatureCelsius - before.battery.temperatureCelsius
                        Text(
                            text = String.format(
                                Locale.US,
                                "Before %.1f°C (%+.1f°C)",
                                before.battery.temperatureCelsius,
                                tempDelta
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.focus_ram_refill_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChecklistStepCard(
    title: String,
    description: String,
    completed: Boolean,
    onToggleCheck: (() -> Unit)?,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (completed) EmeraldPrimary else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (onToggleCheck != null) {
                    Checkbox(
                        checked = completed,
                        onCheckedChange = { onToggleCheck() }
                    )
                } else if (completed) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = EmeraldContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Done",
                                tint = EmeraldOnContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}
