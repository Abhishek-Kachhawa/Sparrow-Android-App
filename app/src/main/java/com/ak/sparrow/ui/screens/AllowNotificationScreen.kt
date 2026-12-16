package com.ak.sparrow.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ak.sparrow.sms.PermissionHelper
import com.ak.sparrow.ui.components.SparrowElevatedCard
import com.ak.sparrow.ui.components.SparrowPillChip
import com.ak.sparrow.ui.components.SparrowPrimaryButton
import com.ak.sparrow.ui.components.SparrowSecondaryButton
import com.ak.sparrow.ui.components.SparrowStatusBadge
import com.ak.sparrow.ui.theme.SparrowSpacing
import com.ak.sparrow.ui.theme.sparrowColors

@Composable
fun AllowNotificationScreen(
    isLoading: Boolean,
    errorMessage: String?,
    fcmToken: String,
    onClearError: () -> Unit,
    onAllowAndSync: () -> Unit,
    onSkip: () -> Unit,
    onPermissionsChanged: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasNotificationPermission by remember {
        mutableStateOf(PermissionHelper.hasNotificationsPermission(context))
    }
    var hasSmsPermission by remember {
        mutableStateOf(PermissionHelper.hasSendSmsPermission(context))
    }
    var hasBatteryUnrestricted by remember {
        mutableStateOf(PermissionHelper.isIgnoringBatteryOptimizations(context))
    }

    val refreshStates = {
        hasNotificationPermission = PermissionHelper.hasNotificationsPermission(context)
        hasSmsPermission = PermissionHelper.hasSendSmsPermission(context)
        hasBatteryUnrestricted = PermissionHelper.isIgnoringBatteryOptimizations(context)
        onPermissionsChanged()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationAndSmsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshStates()
        if (PermissionHelper.hasNotificationsPermission(context)) {
            onAllowAndSync()
        }
    }

    val smsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        refreshStates()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SparrowSpacing.pageMargin, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterLg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }

                SparrowSecondaryButton(
                    text = "Skip",
                    onClick = {
                        if (!isLoading) onSkip()
                    },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm)) {
                Text(
                    text = "Allow Notifications",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Enable Firebase push notifications so Sparrow can receive OTP dispatch requests from your web dashboard and shoot SMS automatically—even when the app is in the background or closed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SparrowElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd)) {
                    PermissionSetupRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "Push Notifications (FCM)",
                        description = "Receives remote OTP dispatch commands and syncs your device FCM token.",
                        granted = hasNotificationPermission,
                        actionLabel = "Allow",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val perms = mutableListOf(Manifest.permission.POST_NOTIFICATIONS)
                                if (!hasSmsPermission) {
                                    perms += Manifest.permission.SEND_SMS
                                }
                                notificationAndSmsLauncher.launch(perms.toTypedArray())
                            } else {
                                onAllowAndSync()
                            }
                        },
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)

                    PermissionSetupRow(
                        icon = Icons.Outlined.Sms,
                        title = "Send SMS Permission",
                        description = "Allows Sparrow to automatically shoot 4 or 6-digit OTP SMS on FCM trigger.",
                        granted = hasSmsPermission,
                        actionLabel = "Enable",
                        onAction = {
                            smsLauncher.launch(Manifest.permission.SEND_SMS)
                        },
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)

                    PermissionSetupRow(
                        icon = Icons.Outlined.BatteryChargingFull,
                        title = "Unrestricted Background",
                        description = "Recommended so FCM wakes Sparrow reliably when the app is terminated.",
                        granted = hasBatteryUnrestricted,
                        actionLabel = "Allow",
                        onAction = {
                            PermissionHelper.requestIgnoreBatteryOptimizations(context)
                        },
                    )

                    if (fcmToken.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.sparrowColors.success,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "FCM token ready: ${fcmToken.take(18)}...",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Column(
            modifier = Modifier.padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(SparrowSpacing.gutterMd),
        ) {
            SparrowPrimaryButton(
                text = when {
                    isLoading -> "Syncing FCM Token..."
                    hasNotificationPermission -> "Sync FCM Token & Continue"
                    else -> "Allow Notifications & Continue"
                },
                enabled = !isLoading,
                onClick = {
                    onClearError()
                    val toRequest = mutableListOf<String>()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                        toRequest += Manifest.permission.POST_NOTIFICATIONS
                    }
                    if (!hasSmsPermission) {
                        toRequest += Manifest.permission.SEND_SMS
                    }
                    if (toRequest.isNotEmpty()) {
                        notificationAndSmsLauncher.launch(toRequest.toTypedArray())
                    } else {
                        onAllowAndSync()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PermissionSetupRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (granted) {
            SparrowStatusBadge(
                text = "Granted",
                containerColor = MaterialTheme.sparrowColors.success.copy(alpha = 0.14f),
                contentColor = MaterialTheme.sparrowColors.success,
            )
        } else {
            SparrowPillChip(
                text = actionLabel,
                selected = true,
                onClick = onAction,
            )
        }
    }
}
