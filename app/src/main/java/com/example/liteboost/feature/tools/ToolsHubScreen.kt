package com.example.liteboost.feature.tools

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

@Composable
fun ToolsHubScreen(
    shizukuAdvancedEnabled: Boolean,
    verifiedWizardStepsCount: Int,
    totalWizardStepsCount: Int,
    maintenanceEnabled: Boolean,
    focusChecklistCount: Int,
    onOpenWizard: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenFocusMode: () -> Unit,
    onOpenShizuku: () -> Unit,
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
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.tools_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.tools_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item(key = "wizard_card") {
                    ToolDestinationCard(
                        iconRes = R.drawable.ic_wizard,
                        title = stringResource(R.string.tools_wizard_card_title),
                        badge = "$verifiedWizardStepsCount / $totalWizardStepsCount verified",
                        badgeSuccess = verifiedWizardStepsCount > 0,
                        description = stringResource(R.string.tools_wizard_card_desc),
                        onClick = onOpenWizard,
                        testTag = "tools_open_wizard"
                    )
                }

                item(key = "focus_card") {
                    ToolDestinationCard(
                        iconRes = R.drawable.ic_bolt,
                        title = stringResource(R.string.tools_focus_card_title),
                        badge = "$focusChecklistCount / 5 steps",
                        badgeSuccess = focusChecklistCount >= 4,
                        description = stringResource(R.string.tools_focus_card_desc),
                        onClick = onOpenFocusMode,
                        testTag = "tools_open_focus"
                    )
                }

                item(key = "maintenance_card") {
                    ToolDestinationCard(
                        iconRes = R.drawable.ic_shield_check,
                        title = stringResource(R.string.tools_maintenance_card_title),
                        badge = if (maintenanceEnabled) "WEEKLY • ON" else "WEEKLY • OFF",
                        badgeSuccess = maintenanceEnabled,
                        description = stringResource(R.string.tools_maintenance_card_desc),
                        onClick = onOpenMaintenance,
                        testTag = "tools_open_maintenance"
                    )
                }

                item(key = "shizuku_card") {
                    ToolDestinationCard(
                        iconRes = R.drawable.ic_terminal,
                        title = stringResource(R.string.tools_shizuku_card_title),
                        badge = if (shizukuAdvancedEnabled) "ADVANCED • ENABLED" else "ADVANCED • OFF",
                        badgeSuccess = shizukuAdvancedEnabled,
                        description = stringResource(R.string.tools_shizuku_card_desc),
                        onClick = onOpenShizuku,
                        testTag = "tools_open_shizuku"
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolDestinationCard(
    iconRes: Int,
    title: String,
    badge: String,
    badgeSuccess: Boolean,
    description: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (badgeSuccess) EmeraldContainer else AmberContainer
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badgeSuccess) EmeraldOnContainer else AmberOnContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
