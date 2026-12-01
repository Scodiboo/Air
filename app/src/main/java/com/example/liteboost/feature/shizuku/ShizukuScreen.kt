package com.example.liteboost.feature.shizuku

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.liteboost.core.model.AnimationScaleSnapshot
import com.example.liteboost.core.model.ShizukuActionLogEntry
import com.example.liteboost.core.model.ShizukuAvailabilityState
import com.example.liteboost.core.model.ShizukuCommandResult
import com.example.liteboost.core.model.ShizukuManageableApp
import com.example.liteboost.core.model.ShizukuTelemetryPair
import com.example.liteboost.core.util.ByteFormatter
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale

@Composable
fun ShizukuScreen(
    uiState: ShizukuUiState,
    onBack: () -> Unit,
    onToggleAdvancedMode: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenOrGetShizuku: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onApplyAnimationScale: (Float) -> Unit,
    onRequestDisableApp: (ShizukuManageableApp) -> Unit,
    onDismissDisableDialog: () -> Unit,
    onConfirmDisableApp: () -> Unit,
    onEnablePackage: (String) -> Unit,
    onRequestReenableAll: (Boolean) -> Unit,
    onConfirmReenableAll: () -> Unit,
    onClearCache: (String) -> Unit,
    onClearLog: () -> Unit,
    onDismissFeedback: () -> Unit,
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
                                .testTag("shizuku_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.shizuku_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AmberContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.shizuku_badge_advanced),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberOnContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (uiState.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            IconButton(
                                onClick = onRefreshStatus,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("shizuku_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.shizuku_btn_refresh)
                                )
                            }
                        }
                    }
                }

                item(key = "advanced_toggle") {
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
                                    text = stringResource(R.string.shizuku_toggle_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.shizuku_toggle_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.advancedModeEnabled,
                                onCheckedChange = onToggleAdvancedMode,
                                modifier = Modifier.testTag("shizuku_advanced_switch")
                            )
                        }
                    }
                }

                item(key = "oem_warning") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = AmberContainer,
                        border = BorderStroke(1.dp, AmberWarning)
                    ) {
                        Text(
                            text = stringResource(R.string.shizuku_oem_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (uiState.advancedModeEnabled) {
                    item(key = "status_card") {
                        ShizukuStatusCard(
                            availability = uiState.availability,
                            onRefresh = onRefreshStatus,
                            onRequestPermission = onRequestPermission,
                            onOpenOrGetShizuku = onOpenOrGetShizuku
                        )
                    }

                    uiState.intentNotice?.let { notice ->
                        item(key = "intent_notice") {
                            FeedbackBanner(
                                isError = false,
                                message = notice,
                                onDismiss = onDismissIntentNotice
                            )
                        }
                    }

                    uiState.lastFeedback?.let { feedback ->
                        item(key = "feedback_banner") {
                            FeedbackBanner(
                                isError = !feedback.success,
                                message = feedback.summary,
                                onDismiss = onDismissFeedback
                            )
                        }
                    }

                    if (uiState.telemetryPair.before != null) {
                        item(key = "telemetry_pair") {
                            BeforeAfterTelemetryCard(pair = uiState.telemetryPair)
                        }
                    }

                    if (uiState.availability == ShizukuAvailabilityState.READY) {
                        item(key = "animation_scales") {
                            ShizukuAnimationScalesCard(
                                scales = uiState.animationScales,
                                isBusy = uiState.isBusy,
                                onApplyScale = onApplyAnimationScale
                            )
                        }
                    }

                    item(key = "undo_list") {
                        UndoListCard(
                            disabledPackages = uiState.disabledUndoPackages,
                            isReady = uiState.availability == ShizukuAvailabilityState.READY,
                            isBusy = uiState.isBusy,
                            onEnablePackage = onEnablePackage,
                            onReenableAll = { onRequestReenableAll(true) }
                        )
                    }

                    if (uiState.availability == ShizukuAvailabilityState.READY) {
                        item(key = "apps_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.shizuku_apps_section),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = stringResource(R.string.shizuku_apps_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = onSearchChanged,
                                    label = { Text("Filter apps by name or package") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("shizuku_app_search")
                                )
                            }
                        }

                        items(
                            items = uiState.visibleApps,
                            key = { "shizuku_app_${it.packageName}" }
                        ) { app ->
                            ShizukuAppRow(
                                app = app,
                                isBusy = uiState.isBusy,
                                onDisableClick = { onRequestDisableApp(app) },
                                onEnableClick = { onEnablePackage(app.packageName) },
                                onClearCacheClick = { onClearCache(app.packageName) }
                            )
                        }
                    }

                    item(key = "action_log") {
                        ActionHistoryCard(
                            entries = uiState.actionHistory,
                            onClearLog = onClearLog
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    val pendingDisable = uiState.pendingDisableTarget
    if (pendingDisable != null) {
        AlertDialog(
            onDismissRequest = onDismissDisableDialog,
            title = { Text(stringResource(R.string.shizuku_confirm_disable_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "App: ${pendingDisable.appName}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Package: ${pendingDisable.packageName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Command: pm disable-user --user 0 ${pendingDisable.packageName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "This package will be added to your Undo List so you can re-enable it anytime. Only disable apps you recognize.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDisableApp,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("shizuku_confirm_disable_btn")
                ) {
                    Text("Disable Package")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDisableDialog,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (uiState.showReenableAllConfirm) {
        AlertDialog(
            onDismissRequest = { onRequestReenableAll(false) },
            title = { Text(stringResource(R.string.shizuku_confirm_reenable_all_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("The following packages will be re-enabled via pm enable:")
                    uiState.disabledUndoPackages.forEach { pkg ->
                        Text(
                            text = "• $pkg",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmReenableAll,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("shizuku_confirm_reenable_all_btn")
                ) {
                    Text("Re-enable All")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onRequestReenableAll(false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ShizukuStatusCard(
    availability: ShizukuAvailabilityState,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenOrGetShizuku: () -> Unit
) {
    val (title, guide, borderColor) = when (availability) {
        ShizukuAvailabilityState.NOT_INSTALLED -> Triple(
            stringResource(R.string.shizuku_state_not_installed_title),
            stringResource(R.string.shizuku_state_not_installed_guide),
            CoralDanger
        )
        ShizukuAvailabilityState.INSTALLED_NOT_RUNNING -> Triple(
            stringResource(R.string.shizuku_state_not_running_title),
            stringResource(R.string.shizuku_state_not_running_guide),
            AmberWarning
        )
        ShizukuAvailabilityState.RUNNING_NO_PERMISSION -> Triple(
            stringResource(R.string.shizuku_state_no_perm_title),
            stringResource(R.string.shizuku_state_no_perm_guide),
            AmberWarning
        )
        ShizukuAvailabilityState.READY -> Triple(
            stringResource(R.string.shizuku_state_ready_title),
            stringResource(R.string.shizuku_state_ready_guide),
            EmeraldPrimary
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shizuku_status_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_terminal),
                    contentDescription = null,
                    tint = borderColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = guide,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (availability) {
                    ShizukuAvailabilityState.NOT_INSTALLED -> {
                        Button(
                            onClick = onOpenOrGetShizuku,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.shizuku_btn_get_shizuku))
                        }
                    }
                    ShizukuAvailabilityState.INSTALLED_NOT_RUNNING -> {
                        Button(
                            onClick = onOpenOrGetShizuku,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.shizuku_btn_open_shizuku))
                        }
                    }
                    ShizukuAvailabilityState.RUNNING_NO_PERMISSION -> {
                        Button(
                            onClick = onRequestPermission,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shizuku_grant_perm_btn")
                        ) {
                            Text(stringResource(R.string.shizuku_btn_grant))
                        }
                    }
                    ShizukuAvailabilityState.READY -> Unit
                }

                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.shizuku_btn_refresh))
                }
            }
        }
    }
}

@Composable
private fun FeedbackBanner(
    isError: Boolean,
    message: String,
    onDismiss: () -> Unit
) {
    val bg = if (isError) CoralContainer else EmeraldContainer
    val fg = if (isError) CoralOnContainer else EmeraldOnContainer
    val border = if (isError) CoralDanger else EmeraldPrimary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = fg
                )
            }
        }
    }
}

@Composable
private fun BeforeAfterTelemetryCard(pair: ShizukuTelemetryPair) {
    val before = pair.before ?: return
    val after = pair.after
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
                text = stringResource(R.string.shizuku_telemetry_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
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
                        text = ByteFormatter.formatBytes((after ?: before).ram.availableBytes),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (after != null) {
                        val delta = after.ram.availableBytes - before.ram.availableBytes
                        Text(
                            text = "Delta: ${ByteFormatter.formatSignedDeltaBytes(delta)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Free Storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ByteFormatter.formatBytes((after ?: before).storage.availableBytes),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (after != null) {
                        val delta = after.storage.availableBytes - before.storage.availableBytes
                        Text(
                            text = "Delta: ${ByteFormatter.formatSignedDeltaBytes(delta)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShizukuAnimationScalesCard(
    scales: AnimationScaleSnapshot?,
    isBusy: Boolean,
    onApplyScale: (Float) -> Unit
) {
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
                text = stringResource(R.string.shizuku_anim_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.shizuku_anim_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (scales != null) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Current: Window %.1fx • Transition %.1fx • Animator %.1fx",
                        scales.windowScale,
                        scales.transitionScale,
                        scales.animatorScale
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onApplyScale(0.5f) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("shizuku_scale_05")
                ) {
                    Text("0.5x")
                }
                OutlinedButton(
                    onClick = { onApplyScale(0f) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("shizuku_scale_0")
                ) {
                    Text("0x (Off)")
                }
                OutlinedButton(
                    onClick = { onApplyScale(1.0f) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("shizuku_scale_10")
                ) {
                    Text("1.0x")
                }
            }
        }
    }
}

@Composable
private fun UndoListCard(
    disabledPackages: Set<String>,
    isReady: Boolean,
    isBusy: Boolean,
    onEnablePackage: (String) -> Unit,
    onReenableAll: () -> Unit
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shizuku_undo_section),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (disabledPackages.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onReenableAll,
                        enabled = isReady && !isBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("shizuku_reenable_all_btn")
                    ) {
                        Text(
                            stringResource(
                                R.string.shizuku_undo_reenable_all,
                                disabledPackages.size
                            )
                        )
                    }
                }
            }
            if (disabledPackages.isEmpty()) {
                Text(
                    text = stringResource(R.string.shizuku_undo_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                disabledPackages.sorted().forEach { pkg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pkg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = { onEnablePackage(pkg) },
                            enabled = isReady && !isBusy,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Re-enable")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShizukuAppRow(
    app: ShizukuManageableApp,
    isBusy: Boolean,
    onDisableClick: () -> Unit,
    onEnableClick: () -> Unit,
    onClearCacheClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shizuku_app_${app.packageName}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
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
                Spacer(modifier = Modifier.width(8.dp))
                if (app.isProtected) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Protected",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Protected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (app.isEnabled) EmeraldContainer else AmberContainer
                    ) {
                        Text(
                            text = if (app.isEnabled) "Enabled" else "Disabled",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (app.isEnabled) EmeraldOnContainer else AmberOnContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (app.isProtected && !app.protectionReason.isNullOrBlank()) {
                Text(
                    text = app.protectionReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (app.isEnabled) {
                        OutlinedButton(
                            onClick = onDisableClick,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shizuku_disable_${app.packageName}")
                        ) {
                            Text("Disable")
                        }
                    } else {
                        Button(
                            onClick = onEnableClick,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shizuku_enable_${app.packageName}")
                        ) {
                            Text("Enable")
                        }
                    }
                    OutlinedButton(
                        onClick = onClearCacheClick,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("shizuku_clear_cache_${app.packageName}")
                    ) {
                        Text("Clear Cache")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionHistoryCard(
    entries: List<ShizukuActionLogEntry>,
    onClearLog: () -> Unit
) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shizuku_log_section),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (entries.isNotEmpty()) {
                    TextButton(
                        onClick = onClearLog,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Clear")
                    }
                }
            }
            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.shizuku_log_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                entries.forEach { entry ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.actionLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (entry.success) EmeraldOnContainer else CoralOnContainer
                                )
                                Text(
                                    text = ByteFormatter.formatTimestamp(entry.timestampMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            entry.targetPackage?.let { pkg ->
                                Text(
                                    text = pkg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
