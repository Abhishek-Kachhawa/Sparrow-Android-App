package com.ak.sparrow.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ak.sparrow.R
import com.ak.sparrow.data.model.PermissionItemState
import com.ak.sparrow.data.model.ThemeMode
import com.ak.sparrow.data.model.UserSettings
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowPillChip
import com.ak.sparrow.ui.components.SparrowPrimaryButton
import com.ak.sparrow.ui.components.SparrowSecondaryButton
import com.ak.sparrow.ui.components.SparrowStatusBadge
import com.ak.sparrow.ui.components.SparrowSwitch
import com.ak.sparrow.ui.components.SparrowTextField
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.sparrowColors

@Composable
fun ProfileScreen(
    settings: UserSettings,
    sentToday: Int,
    sentThisMonth: Int,
    permissions: List<PermissionItemState>,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUpdateProfile: (userName: String, dailyLimit: Int, monthlyLimit: Int) -> Unit,
    onOpenTemplates: () -> Unit,
    onToggleFirstCallOnly: (Boolean) -> Unit,
    onRequestPermissionItem: (PermissionItemState) -> Unit,
    onRequestAllPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showEditDialog by remember { mutableStateOf(false) }
    val missingCount = remember(permissions) { permissions.count { !it.isGranted } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SparrowSpacing.pageMargin,
            end = SparrowSpacing.pageMargin,
            top = 24.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg),
    ) {
        item {
            Column {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Appearance, SMS limits & permissions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // User Profile Card
        item {
            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.avatar_arjun),
                            contentDescription = settings.userName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = settings.userName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Daily $sentToday/${settings.dailyLimit} • Monthly $sentThisMonth/${settings.monthlyLimit}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    SparrowSecondaryButton(
                        text = "Edit",
                        onClick = { showEditDialog = true },
                    )
                }
            }
        }

        // Theme Toggle Section
        item {
            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Switch Sparrow Monochrome theme",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            SparrowPillChip(
                                text = mode.label,
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Automation & Templates Card
        item {
            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenTemplates),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column {
                                Text(
                                    text = "Auto-Reply Templates",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Missed, Incoming, Ongoing & Outgoing",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "First-Call Only",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Only send auto-reply on a caller's first call.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SparrowSwitch(
                            checked = settings.firstCallOnly,
                            onCheckedChange = onToggleFirstCallOnly,
                            contentDescription = "First call only",
                        )
                    }
                }
            }
        }

        // Permissions Section
        item {
            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Permissions",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        SparrowStatusBadge(
                            text = if (missingCount == 0) "All Granted" else "$missingCount Needed",
                            containerColor = if (missingCount == 0) {
                                MaterialTheme.sparrowColors.success.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.sparrowColors.warning.copy(alpha = 0.14f)
                            },
                            contentColor = if (missingCount == 0) {
                                MaterialTheme.sparrowColors.success
                            } else {
                                MaterialTheme.sparrowColors.warning
                            },
                        )
                    }

                    permissions.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)
                        }
                        PermissionRow(
                            item = item,
                            onActionClick = { onRequestPermissionItem(item) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                    ) {
                        if (missingCount > 0) {
                            SparrowPrimaryButton(
                                text = "Grant All",
                                onClick = onRequestAllPermissions,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                        SparrowSecondaryButton(
                            text = "App Settings",
                            onClick = onOpenAppSettings,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }

        if (settings.authToken.isNotBlank()) {
            item {
                SparrowSecondaryButton(
                    text = "Sign Out (${settings.authUser.email})",
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initialName = settings.userName,
            initialDaily = settings.dailyLimit,
            initialMonthly = settings.monthlyLimit,
            onDismiss = { showEditDialog = false },
            onSave = { name, daily, monthly ->
                onUpdateProfile(name, daily, monthly)
                showEditDialog = false
            },
        )
    }
}

@Composable
private fun PermissionRow(
    item: PermissionItemState,
    onActionClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !item.isGranted, onClick = onActionClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (item.isGranted) {
            SparrowStatusBadge(
                text = "Granted",
                containerColor = MaterialTheme.sparrowColors.success.copy(alpha = 0.14f),
                contentColor = MaterialTheme.sparrowColors.success,
            )
        } else {
            SparrowPillChip(
                text = if (item.isBatteryOptimization) "Allow" else "Enable",
                selected = true,
                onClick = onActionClick,
            )
        }
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialDaily: Int,
    initialMonthly: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var dailyText by remember { mutableStateOf(initialDaily.toString()) }
    var monthlyText by remember { mutableStateOf(initialMonthly.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text("Edit Profile & Limits", style = MaterialTheme.typography.headlineMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                SparrowTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Display name",
                )
                SparrowTextField(
                    value = dailyText,
                    onValueChange = { dailyText = it.filter { ch -> ch.isDigit() } },
                    label = "Daily SMS limit",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                SparrowTextField(
                    value = monthlyText,
                    onValueChange = { monthlyText = it.filter { ch -> ch.isDigit() } },
                    label = "Monthly SMS limit",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            SparrowPrimaryButton(
                text = "Save",
                onClick = {
                    val daily = dailyText.toIntOrNull()?.coerceAtLeast(1) ?: initialDaily
                    val monthly = monthlyText.toIntOrNull()?.coerceAtLeast(daily) ?: initialMonthly
                    onSave(name, daily, monthly)
                },
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
