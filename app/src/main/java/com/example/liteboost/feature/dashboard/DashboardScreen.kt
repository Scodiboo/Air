package com.example.liteboost.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.liteboost.core.model.BatteryChargeState
import com.example.liteboost.core.model.BatteryThermalStatus
import com.example.liteboost.core.model.DeviceHealthSnapshot
import com.example.liteboost.core.model.HealthScoreBreakdown
import com.example.liteboost.core.model.ScanBaseline
import com.example.liteboost.core.model.TelemetryDelta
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
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onScanNow: () -> Unit,
    onSaveBaseline: () -> Unit,
    onClearBaseline: () -> Unit,
    onShowScoreBreakdown: (Boolean) -> Unit,
    onShowHonestySheet: (Boolean) -> Unit,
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
                    DashboardHeader(
                        isLowRamDevice = (uiState.contentState as? DashboardContentState.Ready)
                            ?.snapshot?.ram?.isLowRamDevice == true,
                        onOpenHonesty = { onShowHonestySheet(true) }
                    )
                }

                when (val content = uiState.contentState) {
                    DashboardContentState.Loading -> {
                        item(key = "loading") {
                            LoadingTelemetryCard()
                        }
                    }

                    is DashboardContentState.Error -> {
                        item(key = "error") {
                            ErrorTelemetryCard(
                                message = content.message,
                                onRetry = onScanNow
                            )
                        }
                    }

                    is DashboardContentState.Ready -> {
                        val snapshot = content.snapshot

                        item(key = "hero_score") {
                            HeroScoreCard(
                                snapshot = snapshot,
                                isScanning = uiState.isScanning,
                                onScanNow = onScanNow,
                                onOpenBreakdown = { onShowScoreBreakdown(true) }
                            )
                        }

                        item(key = "baseline") {
                            BaselineComparisonCard(
                                baseline = uiState.baseline,
                                delta = uiState.delta,
                                onSaveBaseline = onSaveBaseline,
                                onClearBaseline = onClearBaseline
                            )
                        }

                        item(key = "section_telemetry") {
                            Text(
                                text = stringResource(R.string.section_telemetry),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                            )
                        }

                        item(key = "ram_card") {
                            RamTelemetryCard(snapshot = snapshot)
                        }

                        item(key = "storage_card") {
                            StorageTelemetryCard(snapshot = snapshot)
                        }

                        item(key = "battery_card") {
                            BatteryTelemetryCard(snapshot = snapshot)
                        }

                        item(key = "footprint_card") {
                            OwnFootprintCard(snapshot = snapshot)
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    val readySnapshot = (uiState.contentState as? DashboardContentState.Ready)?.snapshot
    if (uiState.showScoreBreakdown && readySnapshot != null) {
        ScoreBreakdownDialog(
            breakdown = readySnapshot.score,
            onDismiss = { onShowScoreBreakdown(false) }
        )
    }

    if (uiState.showHonestySheet) {
        HonestyLimitsDialog(
            onDismiss = { onShowHonestySheet(false) }
        )
    }
}

@Composable
private fun DashboardHeader(
    isLowRamDevice: Boolean,
    onOpenHonesty: () -> Unit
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
                    painter = painterResource(R.drawable.ic_bolt),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.dashboard_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (isLowRamDevice) {
                    StatusPill(
                        label = "Low-RAM Profile",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(
            onClick = onOpenHonesty,
            modifier = Modifier
                .size(48.dp)
                .testTag("honesty_info_button")
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield_check),
                contentDescription = stringResource(R.string.dashboard_honesty_title),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HeroScoreCard(
    snapshot: DeviceHealthSnapshot,
    isScanning: Boolean,
    onScanNow: () -> Unit,
    onOpenBreakdown: () -> Unit
) {
    val score = snapshot.score
    val accentColor = scoreColor(score.totalScore)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ScoreGaugeRing(
                    score = score.totalScore,
                    accentColor = accentColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(96.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_health_score),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = score.gradeLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = accentColor
                    )
                    Text(
                        text = "Scanned ${ByteFormatter.formatTimestamp(snapshot.scannedAtMillis)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onScanNow,
                    enabled = !isScanning,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scan_now_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.dashboard_scanning))
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.dashboard_scan_now))
                    }
                }

                OutlinedButton(
                    onClick = onOpenBreakdown,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("score_breakdown_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Breakdown")
                }
            }
        }
    }
}

@Composable
private fun ScoreGaugeRing(
    score: Int,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val sweepFraction = (score / 100f).coerceIn(0f, 1f)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = 140f,
                sweepAngle = 260f * sweepFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "/ 100",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BaselineComparisonCard(
    baseline: ScanBaseline?,
    delta: TelemetryDelta?,
    onSaveBaseline: () -> Unit,
    onClearBaseline: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_before_after),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (baseline != null) {
                    Text(
                        text = ByteFormatter.formatTimestamp(baseline.savedAtMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (baseline == null || delta == null) {
                Text(
                    text = "Save a snapshot before cleaning files or restricting apps to measure real storage and RAM changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onSaveBaseline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_baseline_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(stringResource(R.string.dashboard_save_baseline))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeltaMetricChip(
                        label = "Score",
                        value = formatSignedInt(delta.scoreDelta),
                        isPositive = delta.scoreDelta >= 0,
                        modifier = Modifier.weight(1f)
                    )
                    DeltaMetricChip(
                        label = "Free Storage",
                        value = ByteFormatter.formatSignedDeltaBytes(delta.storageFreeDeltaBytes),
                        isPositive = delta.storageFreeDeltaBytes >= 0L,
                        modifier = Modifier.weight(1f)
                    )
                    DeltaMetricChip(
                        label = "Avail RAM",
                        value = ByteFormatter.formatSignedDeltaBytes(delta.ramAvailableDeltaBytes),
                        isPositive = delta.ramAvailableDeltaBytes >= 0L,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveBaseline,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_baseline_button"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Update Baseline")
                    }
                    TextButton(
                        onClick = onClearBaseline,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_baseline_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}

@Composable
private fun DeltaMetricChip(
    label: String,
    value: String,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = if (isPositive) EmeraldPrimary else AmberWarning
            )
        }
    }
}

@Composable
private fun RamTelemetryCard(snapshot: DeviceHealthSnapshot) {
    val ram = snapshot.ram
    val usedPct = (ram.usedFraction * 100f).roundToInt()
    val barColor = when {
        ram.isLowMemoryState -> CoralDanger
        usedPct >= 82 -> AmberWarning
        else -> EmeraldPrimary
    }

    TelemetryMetricCard(
        iconRes = R.drawable.ic_memory,
        title = stringResource(R.string.metric_ram_title),
        statusLabel = if (ram.isLowMemoryState) "Low Memory" else "$usedPct% Used",
        statusContainer = if (ram.isLowMemoryState) CoralContainer else EmeraldContainer,
        statusContent = if (ram.isLowMemoryState) CoralOnContainer else EmeraldOnContainer,
        primaryValue = "${ByteFormatter.formatBytes(ram.availableBytes)} free",
        secondaryValue = "of ${ByteFormatter.formatBytes(ram.totalBytes)}",
        progress = ram.usedFraction,
        progressColor = barColor,
        detailRows = listOf(
            "In active + cached use" to ByteFormatter.formatBytes(ram.usedBytes),
            "Low-memory threshold" to ByteFormatter.formatBytes(ram.lowMemoryThresholdBytes)
        ),
        honestNote = stringResource(R.string.honesty_ram_note)
    )
}

@Composable
private fun StorageTelemetryCard(snapshot: DeviceHealthSnapshot) {
    val storage = snapshot.storage
    val usedPct = (storage.usedFraction * 100f).roundToInt()
    val tight = storage.freePercent < 15
    val barColor = when {
        storage.freePercent < 8 -> CoralDanger
        tight -> AmberWarning
        else -> MaterialTheme.colorScheme.secondary
    }

    TelemetryMetricCard(
        iconRes = R.drawable.ic_storage,
        title = stringResource(R.string.metric_storage_title),
        statusLabel = "${storage.freePercent}% Free",
        statusContainer = if (tight) AmberContainer else MaterialTheme.colorScheme.secondaryContainer,
        statusContent = if (tight) AmberOnContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        primaryValue = "${ByteFormatter.formatBytes(storage.availableBytes)} free",
        secondaryValue = "of ${ByteFormatter.formatBytes(storage.totalBytes)}",
        progress = storage.usedFraction,
        progressColor = barColor,
        detailRows = listOf(
            "Used on /data" to "${ByteFormatter.formatBytes(storage.usedBytes)} ($usedPct%)",
            "System reserved delta" to ByteFormatter.formatBytes(
                (storage.freeBytes - storage.availableBytes).coerceAtLeast(0L)
            )
        ),
        honestNote = stringResource(R.string.honesty_storage_note)
    )
}

@Composable
private fun BatteryTelemetryCard(snapshot: DeviceHealthSnapshot) {
    val battery = snapshot.battery
    val tempStr = if (battery.temperatureCelsius > 0f) {
        String.format(Locale.US, "%.1f °C", battery.temperatureCelsius)
    } else {
        "Unavailable"
    }
    val (thermalContainer, thermalContent) = when (battery.thermalStatus) {
        BatteryThermalStatus.HOT -> CoralContainer to CoralOnContainer
        BatteryThermalStatus.WARM -> AmberContainer to AmberOnContainer
        BatteryThermalStatus.NORMAL, BatteryThermalStatus.COOL -> EmeraldContainer to EmeraldOnContainer
    }

    val chargeLabel = when (battery.chargeState) {
        BatteryChargeState.CHARGING -> "Charging (${battery.pluggedSource})"
        BatteryChargeState.FULL -> "Full (${battery.pluggedSource})"
        BatteryChargeState.DISCHARGING -> "Discharging"
        BatteryChargeState.NOT_CHARGING -> "Not Charging"
        BatteryChargeState.UNKNOWN -> "Unknown"
    }

    TelemetryMetricCard(
        iconRes = R.drawable.ic_battery,
        title = stringResource(R.string.metric_battery_title),
        statusLabel = tempStr,
        statusContainer = thermalContainer,
        statusContent = thermalContent,
        primaryValue = "${battery.levelPercent}%",
        secondaryValue = chargeLabel,
        progress = (battery.levelPercent / 100f).coerceIn(0f, 1f),
        progressColor = when {
            battery.levelPercent <= 15 -> CoralDanger
            battery.levelPercent <= 30 -> AmberWarning
            else -> EmeraldPrimary
        },
        detailRows = listOf(
            "Battery health" to battery.healthLabel,
            "Voltage" to if (battery.voltageMillivolts > 0) "${battery.voltageMillivolts} mV" else "Unavailable"
        ),
        honestNote = stringResource(R.string.honesty_battery_note)
    )
}

@Composable
private fun OwnFootprintCard(snapshot: DeviceHealthSnapshot) {
    val footprint = snapshot.appFootprint
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.metric_footprint_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "0 persistent services • Scan runs only on tap",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                label = ByteFormatter.formatBytes(footprint.totalMeasuredBytes),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun TelemetryMetricCard(
    iconRes: Int,
    title: String,
    statusLabel: String,
    statusContainer: Color,
    statusContent: Color,
    primaryValue: String,
    secondaryValue: String,
    progress: Float,
    progressColor: Color,
    detailRows: List<Pair<String, String>>,
    honestNote: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = progressColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(
                    label = statusLabel,
                    containerColor = statusContainer,
                    contentColor = statusContent
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = primaryValue,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = secondaryValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            detailRows.forEach { (k, v) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = k,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = v,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Text(
                text = honestNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun LoadingTelemetryCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            Text(
                text = "Reading device RAM, StatFs storage, and battery thermistor…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ErrorTelemetryCard(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CoralContainer,
        border = BorderStroke(1.dp, CoralDanger)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Telemetry read failed",
                style = MaterialTheme.typography.titleMedium,
                color = CoralOnContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = CoralOnContainer
            )
            Button(
                onClick = onRetry,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Retry Scan")
            }
        }
    }
}

@Composable
private fun ScoreBreakdownDialog(
    breakdown: HealthScoreBreakdown,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_score_breakdown)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your score (${breakdown.totalScore}/100) is calculated strictly from real hardware readings:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BreakdownRow("Internal Storage Headroom", breakdown.storageScore, breakdown.storageMax)
                BreakdownRow("RAM Availability & Low-Mem", breakdown.ramScore, breakdown.ramMax)
                BreakdownRow("Battery Thermal & Charge", breakdown.batteryScore, breakdown.batteryMax)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun BreakdownRow(label: String, score: Int, max: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "$score / $max",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun HonestyLimitsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dashboard_honesty_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "LiteBoost operates strictly with official non-root Android APIs:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• No fake \"RAM Boost\": Non-root apps cannot clear other apps' memory, and clearing Linux page cache slows reopening apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• No fake \"CPU Cooler\": Temperature is read directly from the battery thermistor; cooling requires reducing real load or screen brightness.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "• Zero always-on service: Telemetry is measured only when you open LiteBoost or run a scheduled weekly WorkManager check.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it")
            }
        }
    )
}

private fun scoreColor(score: Int): Color = when {
    score >= 80 -> EmeraldPrimary
    score >= 55 -> AmberWarning
    else -> CoralDanger
}

private fun formatSignedInt(value: Int): String = when {
    value > 0 -> "+$value"
    else -> value.toString()
}
