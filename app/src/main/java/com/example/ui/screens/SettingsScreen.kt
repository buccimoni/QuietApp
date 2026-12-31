package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DndMode
import com.example.ui.QuietUiState
import com.example.ui.components.ActivityLogRow
import com.example.ui.components.QuietSwitch
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalQuietColors

@Composable
fun SettingsScreen(
    uiState: QuietUiState,
    onBack: () -> Unit,
    onSelectDefaultDndMode: (DndMode) -> Unit,
    onSelectExitDelay: (Int) -> Unit,
    onToggleRestorePrevious: (Boolean) -> Unit,
    onToggleIgnoreSystemUi: (Boolean) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenDndAccess: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatteryOptimization: () -> Unit,
    onClearAllLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val quietColors = LocalQuietColors.current
    var showClearDialog by remember { mutableStateOf(false) }
    val delayOptions = listOf(0, 3, 10, 30)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Global DND Settings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_general_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, quietColors.subtleBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.settings_default_mode),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            DndMode.entries.forEach { mode ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectDefaultDndMode(mode) }
                                        .padding(vertical = 6.dp)
                                        .testTag("default_mode_${mode.storageKey.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = uiState.preferences.defaultDndMode == mode,
                                        onClick = { onSelectDefaultDndMode(mode) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(mode.labelRes),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(mode.descriptionRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                color = quietColors.subtleBorder
                            )

                            Text(
                                text = stringResource(R.string.settings_exit_delay),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_exit_delay_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                delayOptions.forEachIndexed { index, seconds ->
                                    SegmentedButton(
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = delayOptions.size
                                        ),
                                        onClick = { onSelectExitDelay(seconds) },
                                        selected = uiState.preferences.exitDelaySeconds == seconds,
                                        modifier = Modifier.testTag("delay_option_$seconds")
                                    ) {
                                        Text(
                                            text = if (seconds == 0) {
                                                stringResource(R.string.delay_instant)
                                            } else {
                                                stringResource(R.string.delay_seconds_format, seconds)
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 12.dp),
                                color = quietColors.subtleBorder
                            )

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_restore_previous),
                                description = stringResource(R.string.settings_restore_previous_desc),
                                checked = uiState.preferences.restorePreviousFilter,
                                onCheckedChange = onToggleRestorePrevious,
                                testTag = "switch_restore_previous"
                            )

                            Spacer(Modifier.height(10.dp))

                            SettingSwitchRow(
                                title = stringResource(R.string.settings_ignore_system_ui),
                                description = stringResource(R.string.settings_ignore_system_ui_desc),
                                checked = uiState.preferences.ignoreSystemUi,
                                onCheckedChange = onToggleIgnoreSystemUi,
                                testTag = "switch_ignore_system_ui"
                            )
                        }
                    }
                }
            }

            // Permissions & Battery optimization
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.settings_permissions_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, quietColors.subtleBorder)
                    ) {
                        Column {
                            PermissionShortcutRow(
                                title = stringResource(R.string.permission_usage_title),
                                granted = uiState.permissionStatus.hasUsageAccess,
                                icon = Icons.Rounded.QueryStats,
                                onClick = onOpenUsageAccess
                            )
                            HorizontalDivider(color = quietColors.subtleBorder)
                            PermissionShortcutRow(
                                title = stringResource(R.string.permission_dnd_title),
                                granted = uiState.permissionStatus.hasDndAccess,
                                icon = Icons.Rounded.DoNotDisturbOn,
                                onClick = onOpenDndAccess
                            )
                            HorizontalDivider(color = quietColors.subtleBorder)
                            PermissionShortcutRow(
                                title = stringResource(R.string.permission_notification_title),
                                granted = uiState.permissionStatus.hasNotificationPermission,
                                icon = Icons.Rounded.Notifications,
                                onClick = onOpenNotificationSettings
                            )
                            HorizontalDivider(color = quietColors.subtleBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenBatteryOptimization)
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("battery_optimization_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BatterySaver,
                                    contentDescription = null,
                                    tint = if (uiState.permissionStatus.isIgnoringBatteryOptimization) {
                                        quietColors.monitoringActive
                                    } else {
                                        quietColors.warning
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_battery_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (uiState.permissionStatus.isIgnoringBatteryOptimization) {
                                            "制限なしに設定済み"
                                        } else {
                                            stringResource(R.string.settings_battery_desc)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.permissionStatus.isIgnoringBatteryOptimization) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.Warning
                                        },
                                        contentDescription = null,
                                        tint = if (uiState.permissionStatus.isIgnoringBatteryOptimization) {
                                            quietColors.monitoringActive
                                        } else {
                                            quietColors.warning
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (uiState.permissionStatus.isIgnoringBatteryOptimization) {
                                            stringResource(R.string.permission_granted)
                                        } else {
                                            "未設定"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (uiState.permissionStatus.isIgnoringBatteryOptimization) {
                                            quietColors.monitoringActive
                                        } else {
                                            quietColors.warning
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Activity History
            item {
                SectionHeader(
                    title = stringResource(R.string.settings_history_title),
                    actionLabel = if (uiState.recentLogs.isNotEmpty()) {
                        stringResource(R.string.settings_clear_history)
                    } else null,
                    onActionClick = { showClearDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                )
            }

            if (uiState.recentLogs.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, quietColors.subtleBorder)
                    ) {
                        Text(
                            text = stringResource(R.string.no_activity_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.recentLogs, key = { it.id }) { log ->
                    ActivityLogRow(
                        log = log,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Privacy / How it works card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, quietColors.subtleBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.settings_about_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_about_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null
                )
            },
            title = { Text(stringResource(R.string.dialog_clear_history_title)) },
            text = { Text(stringResource(R.string.dialog_clear_history_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllLogs()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(stringResource(R.string.dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        QuietSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionShortcutRow(
    title: String,
    granted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val quietColors = LocalQuietColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) quietColors.monitoringActive else quietColors.warning,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) quietColors.monitoringActive else quietColors.warning,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (granted) stringResource(R.string.permission_granted) else "未設定",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) quietColors.monitoringActive else quietColors.warning
            )
        }
    }
}
