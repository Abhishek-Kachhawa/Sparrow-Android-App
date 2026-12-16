package com.ak.sparrow.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScheduleSend
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Today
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ak.sparrow.R
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.DailyUsageBar
import com.ak.sparrow.ui.components.SparrowActionCard
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowIconButton
import com.ak.sparrow.ui.components.SparrowSwitch
import com.ak.sparrow.ui.theme.SparrowMotion
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.SparrowTheme
import com.ak.sparrow.ui.theme.sparrowColors
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

enum class ActivityPeriod(val label: String) {
    SevenDays("7D"),
    ThirtyDays("30D"),
}

@Composable
fun HomeDashboardScreen(
    userName: String,
    isServiceActive: Boolean,
    activeTemplateTitle: String,
    activeRulesCount: Int,
    dailyRemaining: Int,
    dailyLimit: Int,
    sentToday: Int,
    monthlyRemaining: Int,
    monthlyLimit: Int,
    sentThisMonth: Int,
    sevenDayBars: List<DailyUsageBar>,
    thirtyDayBars: List<DailyUsageBar>,
    onToggleService: (Boolean) -> Unit,
    onNotificationsClick: () -> Unit,
    onSendOtpClick: () -> Unit,
    onScheduleClick: () -> Unit,
    onTemplatesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedPeriod by remember { mutableStateOf(ActivityPeriod.SevenDays) }
    val greeting = remember { timeBasedGreeting() }
    val numberFormat = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    val dailyProgress = if (dailyLimit > 0) {
        (dailyRemaining.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val monthlyProgress = if (monthlyLimit > 0) {
        (monthlyRemaining.toFloat() / monthlyLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding(),
    ) {
        // Top Profile & Wishing Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = SparrowSpacing.pageMargin,
                    end = SparrowSpacing.pageMargin,
                    top = 24.dp,
                    bottom = 16.dp,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.avatar_arjun),
                    contentDescription = userName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                )
                Column {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = userName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            SparrowIconButton(
                icon = Icons.Outlined.Notifications,
                contentDescription = "Notifications",
                onClick = onNotificationsClick,
            )
        }

        // Main Dashboard Content
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SparrowSpacing.pageMargin),
            verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg),
        ) {
            // Service ON/OFF Hero Card
            ServiceHeroCard(
                isServiceActive = isServiceActive,
                activeTemplateTitle = activeTemplateTitle,
                onToggleService = onToggleService,
                onEditTemplates = onTemplatesClick,
            )

            // Daily & Monthly SMS Limits
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
            ) {
                QuotaCard(
                    label = "Daily Left",
                    icon = Icons.Outlined.Today,
                    remainingValue = numberFormat.format(dailyRemaining),
                    totalLabel = "/ ${formatCompactLimit(dailyLimit)}",
                    progress = dailyProgress,
                    footnote = "${numberFormat.format(sentToday)} sent today",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                QuotaCard(
                    label = "Monthly Left",
                    icon = Icons.Outlined.CalendarMonth,
                    remainingValue = numberFormat.format(monthlyRemaining),
                    totalLabel = "/ ${formatCompactLimit(monthlyLimit)}",
                    progress = monthlyProgress,
                    footnote = "${numberFormat.format(sentThisMonth)} sent",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            // SMS Usage Bar Graph Card
            SmsActivityCard(
                selectedPeriod = selectedPeriod,
                onSelectPeriod = { selectedPeriod = it },
                sentToday = sentToday,
                dailyRemaining = dailyRemaining,
                sentThisMonth = sentThisMonth,
                monthlyRemaining = monthlyRemaining,
                bars = if (selectedPeriod == ActivityPeriod.SevenDays) sevenDayBars else thirtyDayBars,
            )

            // Quick Actions Grid
            Column(
                verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Quick Actions",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$activeRulesCount active rules",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
                ) {
                    QuickActionTile(
                        title = "Send OTP",
                        icon = Icons.Outlined.Pin,
                        onClick = onSendOtpClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    QuickActionTile(
                        title = "Schedule",
                        icon = Icons.AutoMirrored.Outlined.ScheduleSend,
                        onClick = onScheduleClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    QuickActionTile(
                        title = "Templates",
                        icon = Icons.Outlined.Description,
                        onClick = onTemplatesClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ServiceHeroCard(
    isServiceActive: Boolean,
    activeTemplateTitle: String,
    onToggleService: (Boolean) -> Unit,
    onEditTemplates: () -> Unit,
) {
    val dotColor by animateColorAsState(
        targetValue = if (isServiceActive) {
            MaterialTheme.sparrowColors.success
        } else {
            MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(SparrowMotion.STATE_CHANGE_MS, easing = EaseOut),
        label = "serviceDotColor",
    )

    SparrowActionCard {
        Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterXs),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = if (isServiceActive) "Service Active" else "Service Paused",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Text(
                        text = "First-Call Auto Reply",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }

                SparrowSwitch(
                    checked = isServiceActive,
                    onCheckedChange = onToggleService,
                    contentDescription = "Toggle Auto-SMS Service",
                    invertedOnDark = true,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isServiceActive) {
                        "Monitoring calls in background using \"$activeTemplateTitle\"."
                    } else {
                        "Auto-reply is paused. Toggle ON to monitor calls."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary)
                        .clickable(onClick = onEditTemplates)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Templates",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuotaCard(
    label: String,
    icon: ImageVector,
    remainingValue: String,
    totalLabel: String,
    progress: Float,
    footnote: String,
    modifier: Modifier = Modifier,
) {
    SparrowElevatedCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.height(SparrowSpacing.gutterMd))

            Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterXs)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = remainingValue,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = totalLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline(),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }

                Text(
                    text = footnote,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SmsActivityCard(
    selectedPeriod: ActivityPeriod,
    onSelectPeriod: (ActivityPeriod) -> Unit,
    sentToday: Int,
    dailyRemaining: Int,
    sentThisMonth: Int,
    monthlyRemaining: Int,
    bars: List<DailyUsageBar>,
) {
    val subtitleText = if (selectedPeriod == ActivityPeriod.SevenDays) {
        "$sentToday sent today • $dailyRemaining left"
    } else {
        "$sentThisMonth sent this month • $monthlyRemaining left"
    }

    SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SMS Activity",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    ActivityPeriod.entries.forEach { period ->
                        val isSelected = selectedPeriod == period
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(SparrowMotion.STATE_CHANGE_MS, easing = EaseOut),
                            label = "periodBg",
                        )
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(SparrowMotion.STATE_CHANGE_MS, easing = EaseOut),
                            label = "periodText",
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(bgColor)
                                .clickable { onSelectPeriod(period) }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor,
                            )
                        }
                    }
                }
            }

            // Monochrome Rounded Bar Chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEach { bar ->
                    val animatedRatio by animateFloatAsState(
                        targetValue = bar.ratio,
                        animationSpec = tween(SparrowMotion.SURFACE_ENTER_MS, easing = EaseOut),
                        label = "barHeight",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterXs),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 24.dp)
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animatedRatio.coerceIn(0.06f, 1f))
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (bar.isHighlighted) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (bar.isHighlighted) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SparrowElevatedCard(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(SparrowSpacing.gutterMd))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private fun timeBasedGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning,"
        in 12..16 -> "Good afternoon,"
        else -> "Good evening,"
    }
}

private fun formatCompactLimit(limit: Int): String {
    return if (limit >= 1000 && limit % 1000 == 0) {
        "${limit / 1000}k"
    } else {
        NumberFormat.getIntegerInstance(Locale.getDefault()).format(limit)
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 884)
@Composable
private fun HomeDashboardPreview() {
    SparrowTheme {
        HomeDashboardScreen(
            userName = "Arjun Mehta",
            isServiceActive = true,
            activeTemplateTitle = "Missed Call Callback",
            activeRulesCount = CallTemplateType.entries.size,
            dailyRemaining = 420,
            dailyLimit = 500,
            sentToday = 80,
            monthlyRemaining = 8450,
            monthlyLimit = 10_000,
            sentThisMonth = 1550,
            sevenDayBars = listOf(
                DailyUsageBar("M", 40, 0.52f),
                DailyUsageBar("T", 25, 0.35f),
                DailyUsageBar("W", 55, 0.68f),
                DailyUsageBar("T", 78, 0.92f, true),
                DailyUsageBar("F", 34, 0.44f),
                DailyUsageBar("S", 62, 0.76f),
                DailyUsageBar("S", 46, 0.58f),
            ),
            thirtyDayBars = emptyList(),
            onToggleService = {},
            onNotificationsClick = {},
            onSendOtpClick = {},
            onScheduleClick = {},
            onTemplatesClick = {},
        )
    }
}
