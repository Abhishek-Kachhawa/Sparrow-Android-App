package com.ak.sparrow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.ak.sparrow.data.local.SmsTemplateEntity
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowIconButton
import com.ak.sparrow.ui.components.SparrowPillChip
import com.ak.sparrow.ui.components.SparrowPrimaryButton
import com.ak.sparrow.ui.components.SparrowSecondaryButton
import com.ak.sparrow.ui.components.SparrowStatusBadge
import com.ak.sparrow.ui.components.SparrowSwitch
import com.ak.sparrow.ui.components.SparrowTextField
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.sparrowColors

@Composable
fun TemplatesScreen(
    templates: List<SmsTemplateEntity>,
    enabledCallTypes: Set<CallTemplateType>,
    firstCallOnly: Boolean,
    onBack: (() -> Unit)?,
    onToggleCallTypeEnabled: (CallTemplateType, Boolean) -> Unit,
    onToggleFirstCallOnly: (Boolean) -> Unit,
    onResetFirstCallHistory: () -> Unit,
    onActivateTemplate: (SmsTemplateEntity) -> Unit,
    onSaveTemplate: (id: Long, title: String, message: String, callType: CallTemplateType, setAsActive: Boolean) -> Unit,
    onDeleteTemplate: (SmsTemplateEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedType by remember { mutableStateOf(CallTemplateType.MISSED) }
    var editingTemplate by remember { mutableStateOf<SmsTemplateEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filteredTemplates = remember(templates, selectedType) {
        templates.filter { it.callType == selectedType }
    }
    val isTypeEnabled = enabledCallTypes.contains(selectedType)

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
        verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        SparrowIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                        )
                    }
                    Column {
                        Text(
                            text = "Templates",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Auto-reply per call state",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SparrowPrimaryButton(
                    text = "New",
                    leadingIcon = Icons.Outlined.Add,
                    onClick = { showCreateDialog = true },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // First-Call Rule Card
        item {
            SparrowElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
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
                                text = "Reply once when a caller calls for the first time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SparrowSwitch(
                            checked = firstCallOnly,
                            onCheckedChange = onToggleFirstCallOnly,
                            contentDescription = "First call only auto reply",
                        )
                    }

                    if (firstCallOnly) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            SparrowSecondaryButton(
                                text = "Reset Caller Memory",
                                onClick = onResetFirstCallHistory,
                            )
                        }
                    }
                }
            }
        }

        // Call Type Tabs: Missed, Incoming, Ongoing, Outgoing
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
            ) {
                CallTemplateType.entries.forEach { type ->
                    SparrowPillChip(
                        text = type.shortLabel,
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                    )
                }
            }
        }

        // Per-Type Enable Switch
        item {
            SparrowElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-reply on ${selectedType.label}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isTypeEnabled) {
                                "Active template below will be sent automatically."
                            } else {
                                "Disabled for ${selectedType.shortLabel.lowercase()} calls."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SparrowSwitch(
                        checked = isTypeEnabled,
                        onCheckedChange = { onToggleCallTypeEnabled(selectedType, it) },
                        contentDescription = "Toggle ${selectedType.label} auto reply",
                    )
                }
            }
        }

        items(filteredTemplates, key = { it.id }) { template ->
            TemplateCard(
                template = template,
                onActivate = { onActivateTemplate(template) },
                onEdit = { editingTemplate = template },
                onDelete = { onDeleteTemplate(template) },
            )
        }
    }

    if (showCreateDialog) {
        TemplateEditorDialog(
            initialTitle = "",
            initialMessage = "",
            initialCallType = selectedType,
            initialSetActive = true,
            isEditing = false,
            onDismiss = { showCreateDialog = false },
            onSave = { title, message, type, active ->
                onSaveTemplate(0L, title, message, type, active)
                selectedType = type
                showCreateDialog = false
            },
        )
    }

    editingTemplate?.let { template ->
        TemplateEditorDialog(
            initialTitle = template.title,
            initialMessage = template.message,
            initialCallType = template.callType,
            initialSetActive = template.isActive,
            isEditing = true,
            onDismiss = { editingTemplate = null },
            onSave = { title, message, type, active ->
                onSaveTemplate(template.id, title, message, type, active)
                selectedType = type
                editingTemplate = null
            },
        )
    }
}

@Composable
private fun TemplateCard(
    template: SmsTemplateEntity,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        onClick = onActivate,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (template.isActive) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceContainerHigh)
        },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (template.isActive) {
                        SparrowStatusBadge(
                            text = "Active",
                            containerColor = MaterialTheme.sparrowColors.success.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.sparrowColors.success,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit template",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!template.isDefault) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete template",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            Text(
                text = template.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${template.message.length} chars",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (template.isActive) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.sparrowColors.success,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Selected for ${template.callType.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.sparrowColors.success,
                        )
                    }
                } else {
                    SparrowPillChip(
                        text = "Set Active",
                        selected = false,
                        onClick = onActivate,
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateEditorDialog(
    initialTitle: String,
    initialMessage: String,
    initialCallType: CallTemplateType,
    initialSetActive: Boolean,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, message: String, callType: CallTemplateType, setAsActive: Boolean) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var message by remember { mutableStateOf(initialMessage) }
    var callType by remember { mutableStateOf(initialCallType) }
    var setAsActive by remember { mutableStateOf(initialSetActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text(
                text = if (isEditing) "Edit Template" else "New SMS Template",
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                SparrowTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Template title",
                    placeholder = "e.g., Driving Right Now",
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Call Trigger",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CallTemplateType.entries.forEach { type ->
                            SparrowPillChip(
                                text = type.shortLabel,
                                selected = callType == type,
                                onClick = { callType = type },
                            )
                        }
                    }
                }

                SparrowTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = "SMS Message",
                    placeholder = "Write your auto-reply message...",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Activate immediately",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    SparrowSwitch(
                        checked = setAsActive,
                        onCheckedChange = { setAsActive = it },
                        contentDescription = "Activate template immediately",
                    )
                }
            }
        },
        confirmButton = {
            SparrowPrimaryButton(
                text = "Save",
                enabled = title.isNotBlank() && message.isNotBlank(),
                onClick = { onSave(title, message, callType, setAsActive) },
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
