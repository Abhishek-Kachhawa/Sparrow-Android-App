package com.ak.sparrow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ak.sparrow.data.local.SmsLogEntity
import com.ak.sparrow.data.model.ContactItem
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowPillChip
import com.ak.sparrow.ui.components.SparrowPrimaryButton
import com.ak.sparrow.ui.components.SparrowStatusBadge
import com.ak.sparrow.ui.components.SparrowTextField
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.SparrowTextTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

@Composable
fun OtpScreen(
    dailyRemaining: Int,
    recentOtpLogs: List<SmsLogEntity>,
    contacts: List<ContactItem>,
    onPickSystemContact: () -> Unit,
    onSendOtp: (phoneNumber: String, contactName: String?, otpCode: String, messageBody: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedContact: ContactItem? = null,
) {
    var phoneNumber by remember(selectedContact) {
        mutableStateOf(selectedContact?.phoneNumber.orEmpty())
    }
    var contactName by remember(selectedContact) {
        mutableStateOf(selectedContact?.name)
    }
    var otpLength by remember { mutableIntStateOf(6) }
    var otpCode by remember { mutableStateOf(generateOtp(6)) }
    var customNote by remember { mutableStateOf("Valid for 10 minutes only. Do not share it with anyone. - Sparrow") }
    var showContactsSheet by remember { mutableStateOf(false) }

    val formattedOtp = remember(otpCode) {
        if (otpCode.length == 6) "${otpCode.take(3)} ${otpCode.drop(3)}" else otpCode
    }
    val previewSms = remember(otpCode, customNote) {
        val tail = customNote.trim()
        if (tail.isNotEmpty()) {
            "<#> Dear User, $otpCode is your OTP for login at Sparrow. $tail"
        } else {
            "<#> Dear User, $otpCode is your OTP for login at Sparrow."
        }
    }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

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
                    text = "Send OTP",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Dispatch instant verification codes via SMS",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg)) {
                    // Phone number + Contact Picker
                    SparrowTextField(
                        value = phoneNumber,
                        onValueChange = {
                            phoneNumber = it
                            if (selectedContact != null && it != selectedContact.phoneNumber) {
                                contactName = null
                            }
                        },
                        label = "Recipient phone number",
                        placeholder = "+91 98204 11892",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (contacts.isNotEmpty()) {
                                        showContactsSheet = true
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

                    if (!contactName.isNullOrBlank()) {
                        Text(
                            text = "Contact: $contactName",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Dark Hero OTP Code Display
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(SparrowSpacing.gutterLg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "One-Time Passcode",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = formattedOtp,
                                style = SparrowTextTokens.MonoOtp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(otpCode))
                                    onShowMessage("OTP copied")
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy OTP",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { otpCode = generateOtp(otpLength) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onPrimary),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Regenerate OTP",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    // Length selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Digits:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SparrowPillChip(
                            text = "4 Digits",
                            selected = otpLength == 4,
                            onClick = {
                                otpLength = 4
                                otpCode = generateOtp(4)
                            },
                        )
                        SparrowPillChip(
                            text = "6 Digits",
                            selected = otpLength == 6,
                            onClick = {
                                otpLength = 6
                                otpCode = generateOtp(6)
                            },
                        )
                    }

                    SparrowTextField(
                        value = customNote,
                        onValueChange = { customNote = it },
                        label = "Message note",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 3,
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "SMS Preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = previewSms,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    SparrowPrimaryButton(
                        text = "Send OTP Now",
                        leadingIcon = Icons.Outlined.Pin,
                        enabled = phoneNumber.isNotBlank(),
                        onClick = {
                            onSendOtp(phoneNumber, contactName, otpCode, previewSms)
                            otpCode = generateOtp(otpLength)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = "$dailyRemaining daily SMS remaining",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (recentOtpLogs.isNotEmpty()) {
            item {
                Text(
                    text = "Recent OTPs",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items(recentOtpLogs.take(5), key = { it.id }) { log ->
                RecentOtpItem(log = log)
            }
        }
    }

    if (showContactsSheet) {
        ContactPickerDialog(
            contacts = contacts,
            onSelect = { item ->
                phoneNumber = item.phoneNumber
                contactName = item.name
                showContactsSheet = false
            },
            onOpenSystemPicker = {
                showContactsSheet = false
                onPickSystemContact()
            },
            onDismiss = { showContactsSheet = false },
        )
    }
}

@Composable
private fun RecentOtpItem(log: SmsLogEntity) {
    val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    SparrowElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = log.contactName ?: log.phoneNumber,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                SparrowStatusBadge(
                    text = log.status.label,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = log.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatter.format(Date(log.timestampMillis)),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun generateOtp(length: Int): String {
    return buildString {
        repeat(length) {
            append(Random.nextInt(0, 10))
        }
    }
}
