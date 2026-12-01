package com.example.liteboost.feature.background

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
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
import com.example.liteboost.core.model.BackgroundAppInfo
import com.example.liteboost.core.model.BackgroundFilterMode
import com.example.liteboost.core.model.BatteryChargeState
import com.example.liteboost.core.model.BatteryMetrics
import com.example.liteboost.data.background.BackgroundHelperClassifier
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralOnContainer
import java.util.Locale

@Composable
fun BackgroundHelperScreen(
    uiState: BackgroundHelperUiState,
    onRefresh: () -> Unit,
    onSelectFilter: (BackgroundFilterMode) -> Unit,
    onShowUsageExplanation: (Boolean) -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenBatteryUsageSummary: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    onOpenAppRestriction: (String) -> Unit,
    onDismissIntentNotice: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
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
                    BackgroundHeader(
                        isLoading = uiState.isLoading,
                        onRefresh = onRefresh
                    )
                }

                item(key = "what_android_allows") {
                    WhatAndroidAllowsCard()
                }

                if (!uiState.usageAccessGranted) {
                    item(key = "usage_limited") {
                        BackgroundUsageLimitedBanner(
                            onGrantClick = { onShowUsageExplanation(true) }
                        )
                    }
                }

                uiState.intentNotice?.let { notice ->
                    item(key = "intent_notice") {
                        IntentNoticeBanner(
                            message = notice,
                            onDismiss = onDismissIntentNotice
                        )
                    }
                }

                uiState.errorMessage?.let { error ->
                    item(key = "error") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = CoralContainer,
                            border = BorderStroke(1.dp, CoralDanger)
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralOnContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                val summary = uiState.result
                if (summary != null) {
                    item(key = "battery_context") {
                        DeviceBatteryContextCard(battery = summary.batteryContext)
                    }
                }

                item(key = "system_battery_links") {
                    SystemBatteryGuidanceCard(
                        onOpenBatteryUsage = onOpenBatteryUsageSummary,
                        onOpenOptimizationList = onOpenBatteryOptimizationSettings
                    )
                }

                item(key = "filters") {
                    BackgroundFilterRow(
                        selectedFilter = uiState.filterMode,
                        usageAccessGranted = uiState.usageAccessGranted,
                        mayRunCount = summary?.mayRunInBackgroundCount ?: 0,
                        frequentCount = summary?.frequentReviewCount ?: 0,
                        totalCount = summary?.apps?.size ?: 0,
                        onSelectFilter = onSelectFilter
                    )
                }

                if (uiState.isLoading && summary == null) {
                    item(key = "loading") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "Aggregating 7-day usage events and manifest traits…",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    val visible = uiState.visibleApps
                    if (visible.isEmpty()) {
                        item(key = "empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "No apps match this filter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(
                            items = visible,
                            key = { it.packageName }
                        ) { app ->
                            BackgroundAppCard(
                                app = app,
                                usageAccessGranted = uiState.usageAccessGranted,
                                onOpenAppRestriction = { onOpenAppRestriction(app.packageName) }
                            )
                        }
                    }
                }

                item(key = "bottom_pad") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (uiState.showUsageExplanation) {
        AlertDialog(
            onDismissRequest = { onShowUsageExplanation(false) },
            title = { Text(stringResource(R.string.apps_usage_explain_title)) },
            text = {
                Text(
                    text = stringResource(R.string.bg_usage_explain_body),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShowUsageExplanation(false)
                        onOpenUsageAccessSettings()
                    },
                    modifier = Modifier.testTag("bg_confirm_usage_access")
                ) {
                    Text(stringResource(R.string.apps_usage_grant))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onShowUsageExplanation(false) },
                    modifier = Modifier.testTag("bg_decline_usage_access")
                ) {
                    Text(stringResource(R.string.apps_usage_continue_limited))
                }
            }
        )
    }
}

@Composable
private fun BackgroundHeader(
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_background),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.bg_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = stringResource(R.string.bg_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(
            onClick = onRefresh,
            enabled = !isLoading,
            modifier = Modifier
                .size(48.dp)
                .testTag("bg_refresh_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh usage frequency",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun WhatAndroidAllowsCard() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bg_what_android_allows_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_shield_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.bg_what_android_allows_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = stringResource(R.string.bg_what_android_allows_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BackgroundUsageLimitedBanner(onGrantClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bg_usage_limited_banner"),
        shape = RoundedCornerShape(16.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Usage Access Off — Manifest Traits Only",
                style = MaterialTheme.typography.titleMedium,
                color = AmberOnContainer
            )
            Text(
                text = "7-day launch frequency requires Usage Access. You can still review apps that declare background services/receivers and open system battery settings.",
                style = MaterialTheme.typography.bodySmall,
                color = AmberOnContainer
            )
            OutlinedButton(
                onClick = onGrantClick,
                modifier = Modifier.height(48.dp)
            ) {
                Text(stringResource(R.string.apps_usage_grant))
            }
        }
    }
}

@Composable
private fun IntentNoticeBanner(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bg_intent_notice_banner"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss notice",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun DeviceBatteryContextCard(battery: BatteryMetrics) {
    val tempLabel = if (battery.temperatureCelsius > 0f) {
        String.format(Locale.US, "%.1f °C", battery.temperatureCelsius)
    } else {
        "Temp N/A"
    }
    val stateLabel = when (battery.chargeState) {
        BatteryChargeState.CHARGING -> "Charging (${battery.pluggedSource})"
        BatteryChargeState.FULL -> "Full (${battery.pluggedSource})"
        BatteryChargeState.DISCHARGING -> "Discharging"
        BatteryChargeState.NOT_CHARGING -> "Not Charging"
        BatteryChargeState.UNKNOWN -> "Unknown"
    }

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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_battery),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Device Battery Context",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Device-wide only • $stateLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${battery.levelPercent}% • $tempLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SystemBatteryGuidanceCard(
    onOpenBatteryUsage: () -> Unit,
    onOpenOptimizationList: () -> Unit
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
                text = "System Battery Controls",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Use Android's built-in power screens to inspect real mAh usage or restrict background activity per app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenBatteryUsage,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_battery_usage_button")
                ) {
                    Text("Battery Usage", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenOptimizationList,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_battery_opt_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text("Optimization", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun BackgroundFilterRow(
    selectedFilter: BackgroundFilterMode,
    usageAccessGranted: Boolean,
    mayRunCount: Int,
    frequentCount: Int,
    totalCount: Int,
    onSelectFilter: (BackgroundFilterMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BackgroundFilterMode.entries.forEach { mode ->
            val count = when (mode) {
                BackgroundFilterMode.ALL -> totalCount
                BackgroundFilterMode.MAY_RUN_IN_BACKGROUND -> mayRunCount
                BackgroundFilterMode.FREQUENT_BRIEF_REVIEW -> frequentCount
            }
            val enabled = mode != BackgroundFilterMode.FREQUENT_BRIEF_REVIEW || usageAccessGranted
            FilterChip(
                selected = selectedFilter == mode,
                enabled = enabled,
                onClick = { onSelectFilter(mode) },
                label = { Text("${mode.label} ($count)") },
                modifier = Modifier.testTag("bg_filter_${mode.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun BackgroundAppCard(
    app: BackgroundAppInfo,
    usageAccessGranted: Boolean,
    onOpenAppRestriction: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bg_app_card_${app.packageName}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (app.isFrequentBriefReview) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val frequencyLine = if (usageAccessGranted) {
                    val fgDuration = BackgroundHelperClassifier.formatDurationShort(app.totalForegroundMillis7d)
                    "Usage frequency: ${app.foregroundMoveCount7d}x in 7d • $fgDuration foreground"
                } else {
                    "Usage frequency: grant Usage Access to view 7d count"
                }
                Text(
                    text = frequencyLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (app.mayRunInBackground) {
                    Text(
                        text = "May run in background (${app.declaredServiceCount} svc, ${app.declaredReceiverCount} rcvr)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (app.isFrequentBriefReview) {
                    Text(
                        text = "Frequent brief use — review background restriction",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenAppRestriction,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("restrict_app_${app.packageName}"),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Restrict")
            }
        }
    }
}
