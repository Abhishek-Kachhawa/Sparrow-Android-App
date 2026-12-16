package com.ak.sparrow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScheduleSend
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ak.sparrow.data.local.ScheduledSmsEntity
import com.ak.sparrow.data.local.SmsTemplateEntity
import com.ak.sparrow.data.model.ContactItem
import com.ak.sparrow.data.model.ScheduledStatus
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowPillChip
import com.ak.sparrow.ui.components.SparrowPrimaryButton
import com.ak.sparrow.ui.components.SparrowSecondaryButton
import com.ak.sparrow.ui.components.SparrowStatusBadge
import com.ak.sparrow.ui.components.SparrowTextField
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.SparrowTextTokens
import com.ak.sparrow.ui.theme.sparrowColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    schedules: List<ScheduledSmsEntity>,
    templates: List<SmsTemplateEntity>,
    contacts: List<ContactItem>,
    onPickSystemContact: () -> Unit,
    onScheduleSms: (phoneNumber: String, contactName: String?, message: String, scheduledAtMillis: Long) -> Unit,
    onCancelSchedule: (ScheduledSmsEntity) -> Unit,
    modifier: Modifier = Modifier,
    selectedContact: ContactItem? = null,
) {
    var phoneNumber by remember(selectedContact) {
        mutableStateOf(selectedContact?.phoneNumber.orEmpty())
    }
    var contactName by remember(selectedContact) {
        mutableStateOf(selectedContact?.name.orEmpty())
    }
    var message by remember { mutableStateOf("") }

    var scheduledAtMillis by remember {
        mutableLongStateOf(System.currentTimeMillis() + 15L * 60L * 1000L)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showContactsDialog by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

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
                    text = "Schedule SMS",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Queue automated messages for any contact",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                    SparrowTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = "Contact phone number",
                        placeholder = "+91 98204 11892",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (contacts.isNotEmpty()) {
                                        showContactsDialog = true
                                    } else {
                                        onPickSystemContact()
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Contacts,
                                    contentDescription = "Pick contact",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                    )

                    SparrowTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = "Contact name (optional)",
                        placeholder = "Rohan Mehta",
                    )

                    if (templates.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Quick-fill from templates",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                templates.take(6).forEach { template ->
                                    SparrowPillChip(
                                        text = template.title,
                                        selected = message == template.message,
                                        onClick = { message = template.message },
                                    )
                                }
                            }
                        }
                    }

                    SparrowTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = "SMS Message",
                        placeholder = "Type message to schedule...",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 5,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { showDatePicker = true }
                                .padding(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                Column {
                                    Text(
                                        text = "Date",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = dateFormatter.format(Date(scheduledAtMillis)),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { showTimePicker = true }
                                .padding(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                Column {
                                    Text(
                                        text = "Time",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = timeFormatter.format(Date(scheduledAtMillis)),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    SparrowPrimaryButton(
                        text = "Schedule SMS",
                        leadingIcon = Icons.AutoMirrored.Outlined.ScheduleSend,
                        enabled = phoneNumber.isNotBlank() && message.isNotBlank(),
                        onClick = {
                            onScheduleSms(
                                phoneNumber,
                                contactName.takeIf { it.isNotBlank() },
                                message,
                                scheduledAtMillis,
                            )
                            message = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            Text(
                text = "Scheduled Queue (${schedules.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (schedules.isEmpty()) {
            item {
                SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No scheduled messages yet. Pick a contact and time above to queue one.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(schedules, key = { it.id }) { item ->
                ScheduledSmsCard(
                    item = item,
                    onCancelOrRemove = { onCancelSchedule(item) },
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = scheduledAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { pickedDate ->
                            val currentCal = Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
                            val pickedCal = Calendar.getInstance().apply { timeInMillis = pickedDate }
                            currentCal.set(
                                pickedCal.get(Calendar.YEAR),
                                pickedCal.get(Calendar.MONTH),
                                pickedCal.get(Calendar.DAY_OF_MONTH),
                            )
                            scheduledAtMillis = currentCal.timeInMillis
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(scheduledAtMillis) {
            Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = scheduledAtMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                        }
                        scheduledAtMillis = updated.timeInMillis
                        showTimePicker = false
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            },
            text = {
                TimePicker(state = timePickerState)
            },
        )
    }

    if (showContactsDialog) {
        ContactPickerDialog(
            contacts = contacts,
            onSelect = { item ->
                phoneNumber = item.phoneNumber
                contactName = item.name
                showContactsDialog = false
            },
            onOpenSystemPicker = {
                showContactsDialog = false
                onPickSystemContact()
            },
            onDismiss = { showContactsDialog = false },
        )
    }
}

@Composable
private fun ScheduledSmsCard(
    item: ScheduledSmsEntity,
    onCancelOrRemove: () -> Unit,
) {
    val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val (bg, fg) = when (item.status) {
        ScheduledStatus.PENDING -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        ScheduledStatus.SENT -> MaterialTheme.sparrowColors.success.copy(alpha = 0.14f) to MaterialTheme.sparrowColors.success
        ScheduledStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
        ScheduledStatus.FAILED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    SparrowElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.contactName ?: item.phoneNumber,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!item.contactName.isNullOrBlank()) {
                        Text(
                            text = item.phoneNumber,
                            style = SparrowTextTokens.MonoMd,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SparrowStatusBadge(
                        text = item.status.label,
                        containerColor = bg,
                        contentColor = fg,
                    )
                    IconButton(onClick = onCancelOrRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Cancel or remove",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text(
                text = item.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "Scheduled • ${formatter.format(Date(item.scheduledAtMillis))}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ContactPickerDialog(
    contacts: List<ContactItem>,
    onSelect: (ContactItem) -> Unit,
    onOpenSystemPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(contacts, search) {
        val q = search.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) contacts else contacts.filter {
            it.name.lowercase(Locale.getDefault()).contains(q) || it.phoneNumber.contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text("Pick Contact", style = MaterialTheme.typography.headlineMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm)) {
                SparrowTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = "Filter contacts",
                    placeholder = "Name or number",
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { onSelect(contact) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = contact.phoneNumber,
                                    style = SparrowTextTokens.MonoMd,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            SparrowSecondaryButton(
                text = "Device Contacts",
                onClick = onOpenSystemPicker,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
