package com.example.liteboost.feature.maintenance

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.liteboost.core.model.MaintenanceDayOfWeek
import com.example.liteboost.core.util.ByteFormatter
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary

@Composable
fun MaintenanceScreen(
    uiState: MaintenanceUiState,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDismissPermissionExplanation: () -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit,
    onSelectDayOfWeek: (MaintenanceDayOfWeek) -> Unit,
    onToggleRequireCharging: (Boolean) -> Unit,
    onRunCheckNow: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismissIntentNotice: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    BackHandler(onBack = onBack)

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionResult(granted)
    }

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
                                .testTag("maintenance_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.maintenance_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.maintenance_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "schedule_toggle") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.maintenance_toggle_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.maintenance_toggle_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.settings.enabled,
                                onCheckedChange = onToggleEnabled,
                                modifier = Modifier.testTag("maintenance_enable_switch")
                            )
                        }
                    }
                }

                if (uiState.permissionDeniedNotice) {
                    item(key = "notif_denied_notice") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("maintenance_denied_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = AmberContainer,
                            border = BorderStroke(1.dp, AmberWarning)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.maintenance_notif_denied_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberOnContainer
                                )
                                OutlinedButton(
                                    onClick = onOpenNotificationSettings,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.maintenance_open_notif_settings))
                                }
                            }
                        }
                    }
                }

                uiState.intentNotice?.let { notice ->
                    item(key = "intent_notice") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissIntentNotice,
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
                }

                item(key = "day_selector") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.maintenance_day_section),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MaintenanceDayOfWeek.entries.forEach { day ->
                                    FilterChip(
                                        selected = uiState.settings.dayOfWeek == day,
                                        onClick = { onSelectDayOfWeek(day) },
                                        label = { Text(day.shortLabel) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("maintenance_day_${day.name}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.maintenance_charging_label),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.maintenance_charging_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = uiState.settings.requireCharging,
                                    onCheckedChange = onToggleRequireCharging,
                                    modifier = Modifier.testTag("maintenance_charging_switch")
                                )
                            }
                        }
                    }
                }

                item(key = "run_now") {
                    Button(
                        onClick = onRunCheckNow,
                        enabled = !uiState.isRunningCheckNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("maintenance_run_now_button")
                    ) {
                        if (uiState.isRunningCheckNow) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.maintenance_run_now))
                    }
                }

                item(key = "last_run_card") {
                    val settings = uiState.settings
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (settings.lastRunTriggeredAlert) AmberWarning
                            else if (settings.lastRunTimestampMillis > 0L) EmeraldPrimary
                            else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_shield_check),
                                    contentDescription = null,
                                    tint = if (settings.lastRunTriggeredAlert) AmberWarning else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.maintenance_last_run_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (settings.lastRunTimestampMillis <= 0L) {
                                Text(
                                    text = stringResource(R.string.maintenance_last_run_never),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Checked: ${ByteFormatter.formatTimestamp(settings.lastRunTimestampMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = settings.lastRunResultSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (settings.lastRunTriggeredAlert) AmberContainer else EmeraldContainer
                                ) {
                                    Text(
                                        text = if (settings.lastRunTriggeredAlert) {
                                            "Threshold crossed (alert eligible)"
                                        } else {
                                            "Within healthy range (silent)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (settings.lastRunTriggeredAlert) AmberOnContainer else EmeraldOnContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val cached = uiState.cachedCounts
                            Text(
                                text = if (cached.scannedAtMillis > 0L) {
                                    "Cached Storage Cleaner scan (${ByteFormatter.formatTimestamp(cached.scannedAtMillis)}): ${cached.oldApksCount} old APK(s), ${cached.largeFilesCount} large file(s)."
                                } else {
                                    "No cached Storage Cleaner scan yet (run Storage Cleaner once to cache old APK and large file counts)."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showPermissionExplanation) {
        AlertDialog(
            onDismissRequest = onDismissPermissionExplanation,
            title = { Text(stringResource(R.string.maintenance_notif_explain_title)) },
            text = { Text(stringResource(R.string.maintenance_notif_explain_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("maintenance_confirm_notif_perm")
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissPermissionExplanation,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Not Now")
                }
            }
        )
    }
}
