package com.ak.sparrow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScheduleSend
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ContactItem
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.sms.CallLogHelper
import com.ak.sparrow.sms.PermissionHelper
import com.ak.sparrow.ui.theme.SparrowMotion
import com.ak.sparrow.ui.viewmodel.SparrowUiState
import com.ak.sparrow.ui.viewmodel.SparrowViewModel
import kotlinx.coroutines.launch

enum class SparrowNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Home("Home", Icons.Filled.Home, Icons.Outlined.Home),
    Logs("Logs", Icons.Outlined.History, Icons.Outlined.History),
    Schedule("Schedule", Icons.AutoMirrored.Outlined.ScheduleSend, Icons.AutoMirrored.Outlined.ScheduleSend),
    Otp("OTP", Icons.Outlined.Pin, Icons.Outlined.Pin),
    Profile("Profile", Icons.Outlined.Person, Icons.Outlined.Person),
}

@Composable
fun MainShellScreen(
    uiState: SparrowUiState,
    viewModel: SparrowViewModel,
    onLoggedOut: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(SparrowNavTab.Home) }
    var showTemplatesScreen by remember { mutableStateOf(false) }
    var pendingServiceEnableAfterPermissions by remember { mutableStateOf(false) }
    var pickedContactForOtp by remember { mutableStateOf<ContactItem?>(null) }
    var pickedContactForSchedule by remember { mutableStateOf<ContactItem?>(null) }
    var contactPickTarget by remember { mutableStateOf<SparrowNavTab?>(null) }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.syncFcmTokenSilentlyIfLoggedIn()
        viewModel.feedback.collect { msg ->
            showMessage(msg)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndContacts()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.onPermissionsResultChanged()
        if (pendingServiceEnableAfterPermissions) {
            pendingServiceEnableAfterPermissions = false
            if (PermissionHelper.hasAutoReplyCorePermissions(context)) {
                viewModel.toggleService(true)
            } else {
                showMessage("Phone, Call Log & SMS permissions are required for Auto-Reply.")
            }
        }
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionsResultChanged()
        if (!granted) {
            showMessage("Permission denied. You can enable it in App Settings.")
        }
    }

    val systemContactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact(),
    ) { uri ->
        if (uri != null) {
            if (!PermissionHelper.hasContactsPermission(context)) {
                singlePermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                return@rememberLauncherForActivityResult
            }
            val contact = CallLogHelper.readContactFromUri(context, uri)
            if (contact != null) {
                when (contactPickTarget) {
                    SparrowNavTab.Otp -> pickedContactForOtp = contact
                    SparrowNavTab.Schedule -> pickedContactForSchedule = contact
                    else -> Unit
                }
            } else {
                showMessage("Selected contact has no phone number.")
            }
        }
    }

    BackHandler(enabled = showTemplatesScreen) {
        showTemplatesScreen = false
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!showTemplatesScreen) {
                SparrowBottomNavigationBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                )
            }
        },
    ) { innerPadding ->
        val contentModifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())

        if (showTemplatesScreen) {
            TemplatesScreen(
                templates = uiState.templates,
                enabledCallTypes = uiState.settings.enabledCallTypes,
                firstCallOnly = uiState.settings.firstCallOnly,
                onBack = { showTemplatesScreen = false },
                onToggleCallTypeEnabled = viewModel::setCallTypeEnabled,
                onToggleFirstCallOnly = viewModel::setFirstCallOnly,
                onResetFirstCallHistory = viewModel::resetFirstCallHistory,
                onActivateTemplate = viewModel::activateTemplate,
                onSaveTemplate = viewModel::saveTemplate,
                onDeleteTemplate = viewModel::deleteTemplate,
                modifier = contentModifier,
            )
        } else {
            when (selectedTab) {
                SparrowNavTab.Home -> {
                    val activeTitle = remember(uiState.templates) {
                        uiState.templates.firstOrNull {
                            it.callType == CallTemplateType.MISSED && it.isActive
                        }?.title
                            ?: uiState.templates.firstOrNull { it.isActive }?.title
                            ?: "Default Reply"
                    }
                    HomeDashboardScreen(
                        userName = uiState.settings.userName,
                        isServiceActive = uiState.settings.isServiceEnabled,
                        activeTemplateTitle = activeTitle,
                        activeRulesCount = uiState.settings.enabledCallTypes.size,
                        dailyRemaining = uiState.dailyRemaining,
                        dailyLimit = uiState.settings.dailyLimit,
                        sentToday = uiState.sentToday,
                        monthlyRemaining = uiState.monthlyRemaining,
                        monthlyLimit = uiState.settings.monthlyLimit,
                        sentThisMonth = uiState.sentThisMonth,
                        sevenDayBars = uiState.sevenDayBars,
                        thirtyDayBars = uiState.thirtyDayBars,
                        onToggleService = { enabled ->
                            if (enabled && !PermissionHelper.hasAutoReplyCorePermissions(context)) {
                                pendingServiceEnableAfterPermissions = true
                                multiPermissionLauncher.launch(PermissionHelper.requiredServicePermissions())
                            } else {
                                viewModel.toggleService(enabled) {
                                    pendingServiceEnableAfterPermissions = true
                                    multiPermissionLauncher.launch(PermissionHelper.requiredServicePermissions())
                                }
                            }
                        },
                        onNotificationsClick = {
                            val missing = uiState.permissions.count { !it.isGranted }
                            if (missing > 0) {
                                showMessage("$missing permission(s) recommended. Check Profile.")
                            } else if (uiState.settings.isServiceEnabled) {
                                showMessage("Auto-SMS service active & monitoring calls.")
                            } else {
                                showMessage("Service paused. Toggle ON to enable auto-replies.")
                            }
                        },
                        onSendOtpClick = { selectedTab = SparrowNavTab.Otp },
                        onScheduleClick = { selectedTab = SparrowNavTab.Schedule },
                        onTemplatesClick = { showTemplatesScreen = true },
                        modifier = contentModifier,
                    )
                }

                SparrowNavTab.Logs -> {
                    LogsScreen(
                        logs = uiState.logs,
                        onClearLogs = viewModel::clearLogs,
                        modifier = contentModifier,
                    )
                }

                SparrowNavTab.Schedule -> {
                    ScheduleScreen(
                        schedules = uiState.schedules,
                        templates = uiState.templates,
                        contacts = uiState.contacts,
                        selectedContact = pickedContactForSchedule,
                        onPickSystemContact = {
                            if (!PermissionHelper.hasContactsPermission(context)) {
                                singlePermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                            } else {
                                contactPickTarget = SparrowNavTab.Schedule
                                systemContactPickerLauncher.launch(null)
                            }
                        },
                        onScheduleSms = { phone, name, msg, time ->
                            if (!PermissionHelper.hasSendSmsPermission(context)) {
                                singlePermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
                            } else {
                                viewModel.scheduleSms(phone, name, msg, time)
                            }
                        },
                        onCancelSchedule = viewModel::cancelSchedule,
                        modifier = contentModifier,
                    )
                }

                SparrowNavTab.Otp -> {
                    val otpLogs = remember(uiState.logs) {
                        uiState.logs.filter { it.category == SmsCategory.OTP }
                    }
                    OtpScreen(
                        dailyRemaining = uiState.dailyRemaining,
                        recentOtpLogs = otpLogs,
                        contacts = uiState.contacts,
                        selectedContact = pickedContactForOtp,
                        onPickSystemContact = {
                            if (!PermissionHelper.hasContactsPermission(context)) {
                                singlePermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                            } else {
                                contactPickTarget = SparrowNavTab.Otp
                                systemContactPickerLauncher.launch(null)
                            }
                        },
                        onSendOtp = { phone, name, code, body ->
                            if (!PermissionHelper.hasSendSmsPermission(context)) {
                                singlePermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
                            } else {
                                viewModel.sendOtp(phone, name, code, body)
                            }
                        },
                        onShowMessage = showMessage,
                        modifier = contentModifier,
                    )
                }

                SparrowNavTab.Profile -> {
                    ProfileScreen(
                        settings = uiState.settings,
                        sentToday = uiState.sentToday,
                        sentThisMonth = uiState.sentThisMonth,
                        permissions = uiState.permissions,
                        onThemeModeChange = viewModel::setThemeMode,
                        onUpdateProfile = viewModel::updateProfile,
                        onOpenTemplates = { showTemplatesScreen = true },
                        onToggleFirstCallOnly = viewModel::setFirstCallOnly,
                        onRequestPermissionItem = { item ->
                            if (item.isBatteryOptimization) {
                                PermissionHelper.requestIgnoreBatteryOptimizations(context)
                            } else if (item.manifestPermission != null) {
                                singlePermissionLauncher.launch(item.manifestPermission)
                            } else {
                                PermissionHelper.openAppSettings(context)
                            }
                        },
                        onRequestAllPermissions = {
                            multiPermissionLauncher.launch(PermissionHelper.allRuntimePermissions())
                        },
                        onOpenAppSettings = {
                            PermissionHelper.openAppSettings(context)
                        },
                        onLogout = { viewModel.logout(onLoggedOut) },
                        modifier = contentModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun SparrowBottomNavigationBar(
    selectedTab: SparrowNavTab,
    onSelectTab: (SparrowNavTab) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.08f),
            ),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SparrowNavTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(SparrowMotion.STATE_CHANGE_MS, easing = EaseOut),
                        label = "navPillColor",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(SparrowMotion.STATE_CHANGE_MS, easing = EaseOut),
                        label = "navIconTint",
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(SparrowMotion.STATE_CHANGE_MS, easing = EaseOut),
                        label = "navLabelColor",
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectTab(tab) },
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillColor)
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = labelColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
