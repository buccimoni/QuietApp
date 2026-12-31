package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DndMode
import com.example.data.InstalledAppInfo
import com.example.ui.AppFilter
import com.example.ui.AppListItemUi
import com.example.ui.QuietUiState
import com.example.ui.components.AppIconImage
import com.example.ui.components.QuietSwitch
import com.example.ui.theme.LocalQuietColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    uiState: QuietUiState,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (AppFilter) -> Unit,
    onShowSystemAppsChange: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    onToggleAppRule: (InstalledAppInfo, Boolean) -> Unit,
    onSaveAppRule: (packageName: String, appLabel: String, isEnabled: Boolean, dndModeOverride: DndMode?, note: String) -> Unit,
    onClearAppRuleOverride: (String) -> Unit,
    loadAppIcon: suspend (String) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val quietColors = LocalQuietColors.current
    val items = uiState.filteredAppItems
    var editingItem by remember { mutableStateOf<AppListItemUi?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_apps),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(
                            R.string.apps_count_format,
                            items.size,
                            uiState.enabledRules.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.testTag("refresh_apps_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "アプリ一覧を更新",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Search bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.search_apps_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "検索をクリア"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = quietColors.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("apps_search_input")
            )

            Spacer(Modifier.height(10.dp))

            // Filter Chips + System App toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.appFilter == AppFilter.ALL,
                    onClick = { onFilterChange(AppFilter.ALL) },
                    label = { Text(stringResource(R.string.filter_all)) },
                    modifier = Modifier.testTag("filter_chip_all")
                )
                FilterChip(
                    selected = uiState.appFilter == AppFilter.ENABLED,
                    onClick = { onFilterChange(AppFilter.ENABLED) },
                    label = { Text(stringResource(R.string.filter_enabled)) },
                    modifier = Modifier.testTag("filter_chip_enabled")
                )
                FilterChip(
                    selected = uiState.appFilter == AppFilter.CUSTOM,
                    onClick = { onFilterChange(AppFilter.CUSTOM) },
                    label = { Text(stringResource(R.string.filter_custom)) },
                    modifier = Modifier.testTag("filter_chip_custom")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onShowSystemAppsChange(!uiState.showSystemApps) }
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.show_system_apps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                QuietSwitch(
                    checked = uiState.showSystemApps,
                    onCheckedChange = onShowSystemAppsChange,
                    modifier = Modifier.testTag("show_system_apps_switch")
                )
            }

            if (uiState.isLoadingApps) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_search_results),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.app.packageName }) { item ->
                        AppRuleRow(
                            item = item,
                            defaultMode = uiState.preferences.defaultDndMode,
                            onToggle = { enabled -> onToggleAppRule(item.app, enabled) },
                            onEditRule = { editingItem = item },
                            loadAppIcon = loadAppIcon
                        )
                    }
                }
            }
        }
    }

    editingItem?.let { item ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingItem = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AppRuleEditorSheet(
                item = item,
                defaultMode = uiState.preferences.defaultDndMode,
                loadAppIcon = loadAppIcon,
                onSave = { isEnabled, modeOverride, note ->
                    onSaveAppRule(
                        item.app.packageName,
                        item.app.label,
                        isEnabled,
                        modeOverride,
                        note
                    )
                    editingItem = null
                },
                onClearOverride = {
                    onClearAppRuleOverride(item.app.packageName)
                    editingItem = null
                }
            )
        }
    }
}

@Composable
private fun AppRuleRow(
    item: AppListItemUi,
    defaultMode: DndMode,
    onToggle: (Boolean) -> Unit,
    onEditRule: () -> Unit,
    loadAppIcon: suspend (String) -> Bitmap?
) {
    val quietColors = LocalQuietColors.current
    val modeLabel = item.effectiveOverride?.let { stringResource(it.labelRes) }
        ?: stringResource(R.string.rule_mode_global)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEditRule)
            .testTag("app_rule_row_${item.app.packageName}"),
        color = if (item.isEnabled) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                quietColors.subtleBorder
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconImage(
                packageName = item.app.packageName,
                appLabel = item.app.label,
                loadIcon = loadAppIcon,
                size = 44.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.isEnabled || item.hasCustomOverride) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (item.effectiveOverride != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (item.effectiveOverride != null) {
                                modeLabel
                            } else {
                                "$modeLabel（${stringResource(defaultMode.labelRes)}）"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.effectiveOverride != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            QuietSwitch(
                checked = item.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("app_switch_${item.app.packageName}")
            )
        }
    }
}

@Composable
private fun AppRuleEditorSheet(
    item: AppListItemUi,
    defaultMode: DndMode,
    loadAppIcon: suspend (String) -> Bitmap?,
    onSave: (Boolean, DndMode?, String) -> Unit,
    onClearOverride: () -> Unit
) {
    var isEnabled by remember(item) { mutableStateOf(item.isEnabled) }
    var selectedOverride by remember(item) { mutableStateOf(item.effectiveOverride) }
    var note by remember(item) { mutableStateOf(item.rule?.note.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconImage(
                packageName = item.app.packageName,
                appLabel = item.app.label,
                loadIcon = loadAppIcon,
                size = 48.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.app.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isEnabled = !isEnabled }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.rule_sheet_enable_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                QuietSwitch(
                    checked = isEnabled,
                    onCheckedChange = { isEnabled = it }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.rule_sheet_mode_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Inherit global option
            ModeOptionRow(
                selected = selectedOverride == null,
                title = "${stringResource(R.string.rule_mode_global)}（${stringResource(defaultMode.labelRes)}）",
                description = "「履歴・設定」タブの既定モードを使用",
                onClick = { selectedOverride = null }
            )

            DndMode.entries.forEach { mode ->
                ModeOptionRow(
                    selected = selectedOverride == mode,
                    title = stringResource(mode.labelRes),
                    description = stringResource(mode.descriptionRes),
                    onClick = { selectedOverride = mode }
                )
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(stringResource(R.string.rule_sheet_note_label)) },
            placeholder = { Text(stringResource(R.string.rule_sheet_note_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (item.hasCustomOverride) {
                OutlinedButton(
                    onClick = onClearOverride,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.rule_sheet_reset))
                }
            }
            Button(
                onClick = { onSave(isEnabled, selectedOverride, note) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("rule_sheet_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.rule_sheet_save))
            }
        }
    }
}

@Composable
private fun ModeOptionRow(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick
        )
        Spacer(Modifier.width(6.dp))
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
    }
}
