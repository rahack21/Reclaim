package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.local.CategoryRuleEntity
import com.example.data.local.MonitoredAppEntity
import com.example.data.model.AppCategory
import com.example.data.model.InstalledAppInfo
import com.example.system.AppBlockerEngine
import com.example.ui.components.CategoryBadge
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.icon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.StillnessUiState
import com.example.util.DateUtils
import kotlin.math.roundToInt

@Composable
fun LimitsScreen(
    uiState: StillnessUiState,
    installedApps: List<InstalledAppInfo>,
    onUpdateCategoryRule: (CategoryRuleEntity) -> Unit,
    onUpsertApp: (MonitoredAppEntity) -> Unit,
    onRemoveApp: (String) -> Unit,
    onRefreshInstalledApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf<AppCategory?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<MonitoredAppEntity?>(null) }
    var curfewPickerTarget by remember { mutableStateOf<Pair<CategoryRuleEntity, Boolean>?>(null) } // Boolean = isStart

    val filteredApps = remember(uiState.monitoredApps, selectedFilter) {
        if (selectedFilter == null) uiState.monitoredApps
        else uiState.monitoredApps.filter { it.category == selectedFilter }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Limits & Curfews",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Set separate daily limits and night curfews for Social Media, Games, or any custom app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Category Rule Cards
            items(uiState.categoryRules, key = { it.category.name }) { rule ->
                CategoryRuleCard(
                    rule = rule,
                    isCurfewNow = AppBlockerEngine.isCategoryCurfewActive(rule.category, uiState.categoryRules),
                    onUpdateRule = onUpdateCategoryRule,
                    onPickStart = { curfewPickerTarget = rule to true },
                    onPickEnd = { curfewPickerTarget = rule to false }
                )
            }

            // Monitored Apps Header + Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Monitored Apps (${uiState.monitoredApps.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedFilter == null,
                                onClick = { selectedFilter = null },
                                label = { Text("All") },
                                modifier = Modifier.testTag("limits_filter_all")
                            )
                        }
                        items(AppCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedFilter == cat,
                                onClick = { selectedFilter = cat },
                                label = { Text(cat.shortLabel) },
                                modifier = Modifier.testTag("limits_filter_${cat.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredApps.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No apps in this list yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap + to add Social Media, Games, or any other app from your device or manually.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { app ->
                    val usedToday = uiState.todayUsage
                        .filter { it.packageName == app.packageName }
                        .sumOf { it.usageMinutes }
                    MonitoredAppRow(
                        app = app,
                        usedMinutes = usedToday,
                        onEdit = { editingApp = app },
                        onToggleEnabled = { onUpsertApp(app.copy(isEnabled = !app.isEnabled)) },
                        onDelete = { onRemoveApp(app.packageName) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                onRefreshInstalledApps()
                showAddSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("limits_add_app_fab")
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.cd_add_app)
            )
        }
    }

    if (showAddSheet) {
        AddAppSheet(
            installedApps = installedApps,
            existingPackages = uiState.monitoredApps.map { it.packageName }.toSet(),
            onDismiss = { showAddSheet = false },
            onAddApp = { appEntity ->
                onUpsertApp(appEntity)
                showAddSheet = false
            }
        )
    }

    editingApp?.let { target ->
        EditAppRuleDialog(
            app = target,
            onDismiss = { editingApp = null },
            onSave = { updated ->
                onUpsertApp(updated)
                editingApp = null
            }
        )
    }

    curfewPickerTarget?.let { (rule, isStart) ->
        CurfewTimePickerDialog(
            title = "${rule.category.label} Curfew ${if (isStart) "Start" else "End"}",
            initialMinutes = if (isStart) rule.curfewStartMinutes else rule.curfewEndMinutes,
            onDismiss = { curfewPickerTarget = null },
            onConfirm = { newMinutes ->
                val updated = if (isStart) {
                    rule.copy(curfewStartMinutes = newMinutes)
                } else {
                    rule.copy(curfewEndMinutes = newMinutes)
                }
                onUpdateCategoryRule(updated)
                curfewPickerTarget = null
            }
        )
    }
}

@Composable
private fun CategoryRuleCard(
    rule: CategoryRuleEntity,
    isCurfewNow: Boolean,
    onUpdateRule: (CategoryRuleEntity) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    val accent = categoryAccentColor(rule.category)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isCurfewNow) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.26f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = rule.category.icon(),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = rule.category.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isCurfewNow) "Curfew active right now" else "Daily limit: ${DateUtils.formatDuration(rule.dailyLimitMinutes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isCurfewNow) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Auto-block",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = rule.autoBlockEnabled,
                        onCheckedChange = { onUpdateRule(rule.copy(autoBlockEnabled = it)) },
                        modifier = Modifier.testTag("category_autoblock_${rule.category.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Slider(
                value = rule.dailyLimitMinutes.toFloat().coerceIn(15f, 240f),
                onValueChange = { value ->
                    val snapped = ((value / 15f).roundToInt() * 15).coerceIn(15, 240)
                    onUpdateRule(rule.copy(dailyLimitMinutes = snapped))
                },
                valueRange = 15f..240f,
                modifier = Modifier.testTag("category_slider_${rule.category.name.lowercase()}")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Night Curfew",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Switch(
                    checked = rule.curfewEnabled,
                    onCheckedChange = { onUpdateRule(rule.copy(curfewEnabled = it)) },
                    modifier = Modifier.testTag("category_curfew_switch_${rule.category.name.lowercase()}")
                )
            }

            if (rule.curfewEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onPickStart)
                            .testTag("category_curfew_start_${rule.category.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "START",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatTimeOfDay(rule.curfewStartMinutes),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onPickEnd)
                            .testTag("category_curfew_end_${rule.category.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "END",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateUtils.formatTimeOfDay(rule.curfewEndMinutes),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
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
private fun MonitoredAppRow(
    app: MonitoredAppEntity,
    usedMinutes: Int,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (app.isCustomAdded) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryBadge(category = app.category)
                        Spacer(modifier = Modifier.width(8.dp))
                        val limitText = if (app.dailyLimitMinutes > 0) {
                            "Limit ${DateUtils.formatDuration(app.dailyLimitMinutes)}"
                        } else {
                            "Category limit"
                        }
                        Text(
                            text = "$limitText • ${DateUtils.formatDuration(usedMinutes)} used",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = app.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                    modifier = Modifier.testTag("app_enable_${app.packageName}")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("app_edit_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit ${app.appName} limit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("app_delete_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove ${app.appName}",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAppSheet(
    installedApps: List<InstalledAppInfo>,
    existingPackages: Set<String>,
    onDismiss: () -> Unit,
    onAddApp: (MonitoredAppEntity) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualPackage by remember { mutableStateOf("") }
    var manualCategory by remember { mutableStateOf(AppCategory.OTHER) }
    var manualLimit by remember { mutableIntStateOf(30) }

    val filteredInstalled = remember(installedApps, searchQuery, existingPackages) {
        installedApps.filter { info ->
            val matches = searchQuery.isBlank() ||
                info.label.contains(searchQuery, ignoreCase = true) ||
                info.packageName.contains(searchQuery, ignoreCase = true)
            matches && info.packageName !in existingPackages
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Add App to Monitor",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))

            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text("Installed Apps") },
                    modifier = Modifier.testTag("add_app_tab_installed")
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text("Custom Entry") },
                    modifier = Modifier.testTag("add_app_tab_custom")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (tabIndex == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    label = { Text("Search installed apps") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_app_search_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (filteredInstalled.isEmpty()) {
                    Text(
                        text = "No matching apps found. Try the Custom Entry tab to add any app manually.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredInstalled, key = { it.packageName }) { info ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddApp(
                                            MonitoredAppEntity(
                                                packageName = info.packageName,
                                                appName = info.label,
                                                category = info.suggestedCategory,
                                                dailyLimitMinutes = if (info.suggestedCategory == AppCategory.GAMES) 30 else 45,
                                                isBlockedInFocus = true,
                                                isCustomAdded = false,
                                                isEnabled = true
                                            )
                                        )
                                    },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = info.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = info.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    CategoryBadge(category = info.suggestedCategory)
                                }
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it },
                        label = { Text("App Name") },
                        placeholder = { Text("e.g., Instagram, YouTube, BGMI") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_app_name_input")
                    )
                    OutlinedTextField(
                        value = manualPackage,
                        onValueChange = { manualPackage = it },
                        label = { Text("Package Name (optional)") },
                        placeholder = { Text("e.g., com.instagram.android") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_app_package_input")
                    )
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = manualCategory == cat,
                                onClick = { manualCategory = cat },
                                label = { Text(cat.shortLabel) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Daily Limit", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = DateUtils.formatDuration(manualLimit),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = manualLimit.toFloat(),
                        onValueChange = { manualLimit = ((it / 5f).roundToInt() * 5).coerceIn(5, 180) },
                        valueRange = 5f..180f
                    )
                    Button(
                        onClick = {
                            val cleanName = manualName.trim()
                            if (cleanName.isNotEmpty()) {
                                val pkg = manualPackage.trim().ifBlank {
                                    "custom.${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                                }
                                onAddApp(
                                    MonitoredAppEntity(
                                        packageName = pkg,
                                        appName = cleanName,
                                        category = manualCategory,
                                        dailyLimitMinutes = manualLimit,
                                        isBlockedInFocus = true,
                                        isCustomAdded = true,
                                        isEnabled = true
                                    )
                                )
                            }
                        },
                        enabled = manualName.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("custom_app_save_button")
                    ) {
                        Text("Add App Rule")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditAppRuleDialog(
    app: MonitoredAppEntity,
    onDismiss: () -> Unit,
    onSave: (MonitoredAppEntity) -> Unit
) {
    var category by remember { mutableStateOf(app.category) }
    var limitMinutes by remember { mutableIntStateOf(app.dailyLimitMinutes) }
    var blockInFocus by remember { mutableStateOf(app.isBlockedInFocus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${app.appName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Per-App Limit", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (limitMinutes == 0) "Category only" else DateUtils.formatDuration(limitMinutes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = limitMinutes.toFloat().coerceIn(0f, 180f),
                    onValueChange = { limitMinutes = ((it / 5f).roundToInt() * 5).coerceIn(0, 180) },
                    valueRange = 0f..180f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Block during Focus Mode", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = blockInFocus, onCheckedChange = { blockInFocus = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        app.copy(
                            category = category,
                            dailyLimitMinutes = limitMinutes,
                            isBlockedInFocus = blockInFocus
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurfewTimePickerDialog(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Set Time")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
