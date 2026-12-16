package com.ak.sparrow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.sparrow.data.local.SmsLogEntity
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.model.SmsDeliveryStatus
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowPillChip
import com.ak.sparrow.ui.components.SparrowSecondaryButton
import com.ak.sparrow.ui.components.SparrowStatusBadge
import com.ak.sparrow.ui.components.SparrowTextField
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.SparrowTextTokens
import com.ak.sparrow.ui.theme.sparrowColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String, val category: SmsCategory?) {
    ALL("All", null),
    AUTO_REPLY("Auto-Reply", SmsCategory.AUTO_REPLY),
    OTP("OTP", SmsCategory.OTP),
    SCHEDULED("Scheduled", SmsCategory.SCHEDULED),
    REMOTE_SMS("Remote SMS", SmsCategory.REMOTE_SMS),
}

@Composable
fun LogsScreen(
    logs: List<SmsLogEntity>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }

    val filteredLogs = remember(logs, searchQuery, selectedFilter) {
        val query = searchQuery.trim().lowercase(Locale.getDefault())
        logs.filter { log ->
            val matchesFilter = selectedFilter.category == null || log.category == selectedFilter.category
            val matchesQuery = query.isEmpty() ||
                log.phoneNumber.lowercase(Locale.getDefault()).contains(query) ||
                (log.contactName?.lowercase(Locale.getDefault())?.contains(query) == true) ||
                log.message.lowercase(Locale.getDefault()).contains(query)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SparrowSpacing.pageMargin,
            end = SparrowSpacing.pageMargin,
            top = 24.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "SMS Logs",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${filteredLogs.size} dispatched messages",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (logs.isNotEmpty()) {
                    SparrowSecondaryButton(
                        text = "Clear",
                        onClick = onClearLogs,
                    )
                }
            }
        }

        item {
            SparrowTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search logs",
                placeholder = "Name, number, or message",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
            ) {
                LogFilter.entries.forEach { filter ->
                    SparrowPillChip(
                        text = filter.label,
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(SparrowSpacing.gutterSm))
                SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "No SMS logs yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Auto-replies, OTPs, and scheduled SMS sent by Sparrow will appear here with live delivery status.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                SmsLogCard(log = log)
            }
        }
    }
}

@Composable
private fun SmsLogCard(log: SmsLogEntity) {
    val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val timeText = remember(log.timestampMillis) { formatter.format(Date(log.timestampMillis)) }

    val (badgeBg, badgeFg) = when (log.status) {
        SmsDeliveryStatus.DELIVERED -> MaterialTheme.sparrowColors.success.copy(alpha = 0.14f) to MaterialTheme.sparrowColors.success
        SmsDeliveryStatus.SENT -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        SmsDeliveryStatus.PENDING -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
        SmsDeliveryStatus.FAILED,
        SmsDeliveryStatus.SKIPPED_LIMIT -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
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
                        text = log.contactName ?: log.phoneNumber,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!log.contactName.isNullOrBlank()) {
                        Text(
                            text = log.phoneNumber,
                            style = SparrowTextTokens.MonoMd,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SparrowStatusBadge(
                    text = log.status.label,
                    containerColor = badgeBg,
                    contentColor = badgeFg,
                )
            }

            Text(
                text = log.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterXs)) {
                    SparrowStatusBadge(
                        text = log.category.label,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                    if (log.callType != null) {
                        SparrowStatusBadge(
                            text = log.callType.shortLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = timeText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
