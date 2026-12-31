package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppRuleEntity
import com.example.data.DndMode
import com.example.ui.QuietUiState
import com.example.ui.components.ActivityLogRow
import com.example.ui.components.AppIconImage
import com.example.ui.components.QuietSwitch
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.systemDndFilterLabel
import com.example.ui.theme.LocalQuietColors

@Composable
fun HomeScreen(
    uiState: QuietUiState,
    onToggleMonitoring: (Boolean) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenDndAccess: () -> Unit,
    onOpenBatteryOptimization: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToSettings: () -> Unit,
    loadAppIcon: suspend (String) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val quietColors = LocalQuietColors.current
    val enabledRules = uiState.enabledRules
    val isDndActive = uiState.preferences.isMonitoringEnabled &&
        uiState.preferences.isDndActivatedByApp &&
        uiState.runtime.activeDndPackage.isNotBlank()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "集中アプリ自動サイレント",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, quietColors.subtleBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNavigateToSettings)
                            .testTag("home_settings_shortcut")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.nav_settings),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            item {
                HeroStatusCard(
                    uiState = uiState,
                    isDndActive = isDndActive,
                    onToggleMonitoring = onToggleMonitoring
                )
            }

            // Stats Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        label = stringResource(R.string.stat_enabled_apps),
                        value = "${enabledRules.size}",
                        icon = Icons.Rounded.Apps,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToApps)
                            .testTag("stat_enabled_apps_card")
                    )
                    StatCard(
                        label = stringResource(R.string.stat_today_switches),
                        value = "${uiState.todayActivations}",
                        icon = Icons.Rounded.DoNotDisturbOn,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = stringResource(R.string.stat_default_mode),
                        value = when (uiState.preferences.defaultDndMode) {
                            DndMode.PRIORITY -> "優先"
                            DndMode.ALARMS -> "アラーム"
                            DndMode.NONE -> "完全"
                        },
                        icon = Icons.Rounded.Shield,
                        tint = quietColors.monitoringActive,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateToSettings)
                    )
                }
            }

            // Permission Setup Checklist
            if (!uiState.permissionStatus.allSetupComplete || !uiState.permissionStatus.hasNotificationPermission) {
                item {
                    PermissionSetupSection(
                        hasUsageAccess = uiState.permissionStatus.hasUsageAccess,
                        hasDndAccess = uiState.permissionStatus.hasDndAccess,
                        isIgnoringBatteryOptimization = uiState.permissionStatus.isIgnoringBatteryOptimization,
                        hasNotificationPermission = uiState.permissionStatus.hasNotificationPermission,
                        onOpenUsageAccess = onOpenUsageAccess,
                        onOpenDndAccess = onOpenDndAccess,
                        onOpenBatteryOptimization = onOpenBatteryOptimization,
                        onRequestNotificationPermission = onRequestNotificationPermission
                    )
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = quietColors.monitoringContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, quietColors.monitoringActive.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = quietColors.monitoringActive,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.permission_all_ready),
                                style = MaterialTheme.typography.titleSmall,
                                color = quietColors.onMonitoringContainer
                            )
                        }
                    }
                }
            }

            // Active target apps preview
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.selected_apps_title),
                        actionLabel = stringResource(R.string.manage_all_apps),
                        onActionClick = onNavigateToApps,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (enabledRules.isEmpty()) {
                        EmptyRulesCard(onChooseApps = onNavigateToApps)
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(enabledRules, key = { it.packageName }) { rule ->
                                TargetAppChipCard(
                                    rule = rule,
                                    defaultMode = uiState.preferences.defaultDndMode,
                                    isActiveNow = uiState.runtime.activeDndPackage == rule.packageName,
                                    loadAppIcon = loadAppIcon,
                                    onClick = onNavigateToApps
                                )
                            }
                        }
                    }
                }
            }

            // Recent activity preview
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.recent_activity_title),
                        actionLabel = if (uiState.recentLogs.isNotEmpty()) {
                            stringResource(R.string.view_all_history)
                        } else null,
                        onActionClick = onNavigateToSettings,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (uiState.recentLogs.isEmpty()) {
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
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.recentLogs.take(3).forEach { log ->
                                ActivityLogRow(
                                    log = log,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    uiState: QuietUiState,
    isDndActive: Boolean,
    onToggleMonitoring: (Boolean) -> Unit
) {
    val quietColors = LocalQuietColors.current
    val permsOk = uiState.permissionStatus.allSetupComplete
    val isMonitoring = uiState.preferences.isMonitoringEnabled && uiState.permissionStatus.allRequiredGranted

    val statusLabel = when {
        !permsOk -> stringResource(R.string.status_permission_needed)
        isDndActive -> stringResource(R.string.status_dnd_active)
        isMonitoring -> stringResource(R.string.status_monitoring)
        else -> stringResource(R.string.status_paused)
    }

    val (dotColor, pillContainer, pillContent) = when {
        !permsOk -> Triple(quietColors.warning, quietColors.warningContainer, quietColors.onWarningContainer)
        isDndActive -> Triple(
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        isMonitoring -> Triple(
            quietColors.monitoringActive,
            quietColors.monitoringContainer,
            quietColors.onMonitoringContainer
        )
        else -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val subtitle = when {
        !permsOk -> stringResource(R.string.hero_subtitle_permission)
        isDndActive -> stringResource(
            R.string.hero_subtitle_active,
            uiState.runtime.activeDndLabel.ifBlank { uiState.runtime.activeDndPackage }
        )
        isMonitoring && uiState.enabledRules.isEmpty() -> stringResource(R.string.hero_subtitle_no_rules)
        isMonitoring -> stringResource(R.string.hero_subtitle_monitoring)
        else -> stringResource(R.string.hero_subtitle_paused)
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_quiet_hero_1798651295962)
    } else {
        null
    }

    val infiniteTransition = rememberInfiniteTransition(label = "quiet_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF131826)),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDndActive) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            } else {
                quietColors.subtleBorder
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Generated calm ambient artwork
            AsyncImage(
                model = R.drawable.img_quiet_hero_1798651295962,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                alpha = if (isDndActive) 0.85f else if (isMonitoring) 0.62f else 0.35f,
                modifier = Modifier.matchParentSize()
            )

            // Scrim for sharp legibility
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xEE0E1117),
                                Color(0xB80E1117),
                                Color(0x450E1117)
                            )
                        )
                    )
            )

            // Subtle live concentric ring while monitoring or DND active
            if (isMonitoring) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width * 0.82f, size.height * 0.45f)
                    val baseRadius = size.minDimension * 0.25f
                    val ringColor = if (isDndActive) Color(0xFFB39DFF) else Color(0xFF5ED4B3)
                    drawCircle(
                        color = ringColor.copy(alpha = (1f - pulse) * 0.32f),
                        radius = baseRadius + pulse * size.minDimension * 0.55f,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(
                        label = statusLabel,
                        dotColor = dotColor,
                        containerColor = pillContainer,
                        contentColor = pillContent
                    )

                    QuietSwitch(
                        checked = uiState.preferences.isMonitoringEnabled,
                        onCheckedChange = onToggleMonitoring,
                        checkedTrackColor = if (isDndActive) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            quietColors.monitoringActive
                        },
                        checkedThumbColor = Color.White,
                        modifier = Modifier.testTag("master_monitoring_switch")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isDndActive) {
                            "サイレントモード適用中"
                        } else if (isMonitoring) {
                            stringResource(R.string.master_switch_label)
                        } else {
                            "自動切替はオフです"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFE8EDFF)
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC2CAE0)
                    )
                }

                AnimatedVisibility(
                    visible = uiState.runtime.pendingDeactivateSecondsLeft > 0,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = quietColors.warningContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "あと ${uiState.runtime.pendingDeactivateSecondsLeft}秒 でDNDを解除します",
                            style = MaterialTheme.typography.labelLarge,
                            color = quietColors.onWarningContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroInfoMiniPill(
                        label = stringResource(R.string.system_dnd_label),
                        value = systemDndFilterLabel(uiState.runtime.systemInterruptionFilter),
                        modifier = Modifier.weight(1f)
                    )
                    HeroInfoMiniPill(
                        label = stringResource(R.string.current_app_label),
                        value = uiState.runtime.currentForegroundLabel.ifBlank { "—" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroInfoMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0x66161B24),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0x33FFFFFF))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9AA5BE),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFE8EDFF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val quietColors = LocalQuietColors.current
    Surface(
        modifier = modifier.clip(RoundedCornerShape(18.dp)),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, quietColors.subtleBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionSetupSection(
    hasUsageAccess: Boolean,
    hasDndAccess: Boolean,
    isIgnoringBatteryOptimization: Boolean,
    hasNotificationPermission: Boolean,
    onOpenUsageAccess: () -> Unit,
    onOpenDndAccess: () -> Unit,
    onOpenBatteryOptimization: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.permission_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!hasDndAccess) {
            PermissionActionCard(
                title = stringResource(R.string.permission_dnd_title),
                description = stringResource(R.string.permission_dnd_desc),
                actionLabel = stringResource(R.string.permission_open_settings),
                icon = Icons.Rounded.DoNotDisturbOn,
                onClick = onOpenDndAccess,
                testTag = "grant_dnd_access_button"
            )
        }
        if (!hasUsageAccess) {
            PermissionActionCard(
                title = stringResource(R.string.permission_usage_title),
                description = stringResource(R.string.permission_usage_desc),
                actionLabel = stringResource(R.string.permission_open_settings),
                icon = Icons.Rounded.QueryStats,
                onClick = onOpenUsageAccess,
                testTag = "grant_usage_access_button"
            )
        }
        if (!isIgnoringBatteryOptimization) {
            PermissionActionCard(
                title = stringResource(R.string.permission_battery_title),
                description = stringResource(R.string.permission_battery_desc),
                actionLabel = stringResource(R.string.settings_battery_action),
                icon = Icons.Rounded.BatterySaver,
                onClick = onOpenBatteryOptimization,
                testTag = "grant_battery_optimization_button"
            )
        }
        if (!hasNotificationPermission) {
            PermissionActionCard(
                title = stringResource(R.string.permission_notification_title),
                description = stringResource(R.string.permission_notification_desc),
                actionLabel = stringResource(R.string.permission_allow),
                icon = Icons.Rounded.Notifications,
                onClick = onRequestNotificationPermission,
                testTag = "grant_notification_button",
                isOptional = true
            )
        }
    }
}

@Composable
private fun PermissionActionCard(
    title: String,
    description: String,
    actionLabel: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    isOptional: Boolean = false
) {
    val quietColors = LocalQuietColors.current
    val accent = if (isOptional) MaterialTheme.colorScheme.primary else quietColors.warning
    val container = if (isOptional) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        quietColors.warningContainer.copy(alpha = 0.5f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = container,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag(testTag)
            ) {
                Text(actionLabel)
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyRulesCard(onChooseApps: () -> Unit) {
    val quietColors = LocalQuietColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, quietColors.subtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = stringResource(R.string.no_apps_selected_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.no_apps_selected_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onChooseApps,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("empty_choose_apps_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.choose_apps_button))
            }
        }
    }
}

@Composable
private fun TargetAppChipCard(
    rule: AppRuleEntity,
    defaultMode: DndMode,
    isActiveNow: Boolean,
    loadAppIcon: suspend (String) -> Bitmap?,
    onClick: () -> Unit
) {
    val quietColors = LocalQuietColors.current
    val effectiveMode = DndMode.fromKeyOrNull(rule.dndModeOverride) ?: defaultMode
    Surface(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = if (isActiveNow) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActiveNow) {
                MaterialTheme.colorScheme.secondary
            } else {
                quietColors.subtleBorder
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppIconImage(
                packageName = rule.packageName,
                appLabel = rule.appLabel,
                loadIcon = loadAppIcon,
                size = 40.dp
            )
            Text(
                text = rule.appLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(effectiveMode.labelRes),
                style = MaterialTheme.typography.bodySmall,
                color = if (isActiveNow) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
