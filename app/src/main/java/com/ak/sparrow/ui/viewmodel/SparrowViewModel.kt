package com.ak.sparrow.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.ak.sparrow.SparrowApplication
import com.ak.sparrow.data.local.ScheduledSmsEntity
import com.ak.sparrow.data.local.SmsLogEntity
import com.ak.sparrow.data.local.SmsTemplateEntity
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ContactItem
import com.ak.sparrow.data.model.DailyUsageBar
import com.ak.sparrow.data.model.PermissionItemState
import com.ak.sparrow.data.model.ScheduledStatus
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.model.SmsDeliveryStatus
import com.ak.sparrow.data.model.ThemeMode
import com.ak.sparrow.data.model.UserSettings
import com.ak.sparrow.data.remote.DeviceInfoCollector
import com.ak.sparrow.data.remote.SparrowAuthApi
import com.ak.sparrow.sms.CallLogHelper
import com.ak.sparrow.sms.PermissionHelper
import com.ak.sparrow.worker.ScheduledSmsWorker
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class AuthUiState(
    val isLoading: Boolean = false,
    val pendingEmail: String = "",
    val otpExpiryMinutes: Int = 5,
    val errorMessage: String? = null,
)

data class SparrowUiState(
    val isReady: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val sentToday: Int = 0,
    val sentThisMonth: Int = 0,
    val logs: List<SmsLogEntity> = emptyList(),
    val templates: List<SmsTemplateEntity> = emptyList(),
    val schedules: List<ScheduledSmsEntity> = emptyList(),
    val sevenDayBars: List<DailyUsageBar> = emptyList(),
    val thirtyDayBars: List<DailyUsageBar> = emptyList(),
    val contacts: List<ContactItem> = emptyList(),
    val permissions: List<PermissionItemState> = emptyList(),
) {
    val dailyRemaining: Int
        get() = (settings.dailyLimit - sentToday).coerceAtLeast(0)

    val monthlyRemaining: Int
        get() = (settings.monthlyLimit - sentThisMonth).coerceAtLeast(0)

    val dailyRemainingRatio: Float
        get() = if (settings.dailyLimit > 0) {
            dailyRemaining.toFloat() / settings.dailyLimit.toFloat()
        } else {
            0f
        }

    val monthlyRemainingRatio: Float
        get() = if (settings.monthlyLimit > 0) {
            monthlyRemaining.toFloat() / settings.monthlyLimit.toFloat()
        } else {
            0f
        }
}

class SparrowViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SparrowApplication
    private val repository = app.container.repository
    private val smsDispatcher = app.container.smsDispatcher
    private val serviceController = app.container.serviceController
    private val workManager by lazy { WorkManager.getInstance(app) }

    private val permissionsFlow = MutableStateFlow(PermissionHelper.buildPermissionList(app))
    private val contactsFlow = MutableStateFlow<List<ContactItem>>(emptyList())

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedback: SharedFlow<String> = _feedback.asSharedFlow()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    val uiState: StateFlow<SparrowUiState> = combine(
        repository.userSettings,
        repository.observeSentTodayCount(),
        repository.observeSentThisMonthCount(),
        repository.allLogs,
        repository.allTemplates,
        repository.allSchedules,
        repository.observeLogsLast30Days(),
        permissionsFlow,
        contactsFlow,
    ) { values ->
        val settings = values[0] as UserSettings
        val sentToday = values[1] as Int
        val sentThisMonth = values[2] as Int
        @Suppress("UNCHECKED_CAST")
        val logs = values[3] as List<SmsLogEntity>
        @Suppress("UNCHECKED_CAST")
        val templates = values[4] as List<SmsTemplateEntity>
        @Suppress("UNCHECKED_CAST")
        val schedules = values[5] as List<ScheduledSmsEntity>
        @Suppress("UNCHECKED_CAST")
        val logs30 = values[6] as List<SmsLogEntity>
        @Suppress("UNCHECKED_CAST")
        val permissions = values[7] as List<PermissionItemState>
        @Suppress("UNCHECKED_CAST")
        val contacts = values[8] as List<ContactItem>

        SparrowUiState(
            isReady = true,
            settings = settings,
            sentToday = sentToday,
            sentThisMonth = sentThisMonth,
            logs = logs,
            templates = templates,
            schedules = schedules,
            sevenDayBars = buildSevenDayBars(logs30),
            thirtyDayBars = buildThirtyDayBars(logs30),
            contacts = contacts,
            permissions = permissions,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SparrowUiState(),
    )

    init {
        refreshPermissionsAndContacts()
    }

    fun refreshPermissionsAndContacts() {
        permissionsFlow.value = PermissionHelper.buildPermissionList(app)
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                CallLogHelper.loadContacts(app, limit = 100)
            }
            contactsFlow.value = loaded
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
        }
    }

    fun toggleService(enabled: Boolean, onMissingPermissions: () -> Unit = {}) {
        viewModelScope.launch {
            if (enabled && !PermissionHelper.hasAutoReplyCorePermissions(app)) {
                onMissingPermissions()
                return@launch
            }
            val updated = serviceController.setServiceEnabled(enabled)
            if (enabled && !updated) {
                onMissingPermissions()
                _feedback.tryEmit("Grant Phone, Call Log, and SMS permissions to enable auto-reply.")
            } else if (enabled) {
                _feedback.tryEmit("Auto-SMS service started in background.")
            } else {
                _feedback.tryEmit("Auto-SMS service paused.")
            }
        }
    }

    fun onPermissionsResultChanged() {
        refreshPermissionsAndContacts()
    }

    fun sendOtp(
        phoneNumber: String,
        contactName: String?,
        otpCode: String,
        messageBody: String,
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                smsDispatcher.sendSms(
                    phoneNumber = phoneNumber,
                    contactName = contactName,
                    message = messageBody,
                    category = SmsCategory.OTP,
                )
            }
            if (result.success) {
                _feedback.tryEmit("OTP $otpCode queued to $phoneNumber")
            } else {
                _feedback.tryEmit(result.message)
            }
        }
    }

    fun scheduleSms(
        phoneNumber: String,
        contactName: String?,
        message: String,
        scheduledAtMillis: Long,
    ) {
        viewModelScope.launch {
            val cleanedPhone = phoneNumber.trim()
            val cleanedMsg = message.trim()
            if (cleanedPhone.isEmpty() || cleanedMsg.isEmpty()) {
                _feedback.tryEmit("Enter a phone number and message.")
                return@launch
            }
            if (!PermissionHelper.hasSendSmsPermission(app)) {
                _feedback.tryEmit("Grant Send SMS permission before scheduling.")
                return@launch
            }

            val delayMillis = (scheduledAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val scheduleId = withContext(Dispatchers.IO) {
                repository.createSchedule(
                    phoneNumber = cleanedPhone,
                    contactName = contactName?.takeIf { it.isNotBlank() }
                        ?: CallLogHelper.resolveContactName(app, cleanedPhone),
                    message = cleanedMsg,
                    scheduledAtMillis = scheduledAtMillis,
                )
            }

            val input = Data.Builder()
                .putLong(ScheduledSmsWorker.KEY_SCHEDULE_ID, scheduleId)
                .build()

            val request = OneTimeWorkRequestBuilder<ScheduledSmsWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .build()

            workManager.enqueue(request)
            withContext(Dispatchers.IO) {
                repository.attachWorkRequestId(scheduleId, request.id.toString())
            }
            _feedback.tryEmit("SMS scheduled successfully.")
        }
    }

    fun cancelSchedule(schedule: ScheduledSmsEntity) {
        viewModelScope.launch {
            schedule.workRequestId?.let { idStr ->
                runCatching { workManager.cancelWorkById(UUID.fromString(idStr)) }
            }
            withContext(Dispatchers.IO) {
                if (schedule.status == ScheduledStatus.PENDING) {
                    repository.updateScheduleStatus(schedule.id, ScheduledStatus.CANCELLED)
                } else {
                    repository.deleteSchedule(schedule)
                }
            }
            _feedback.tryEmit(
                if (schedule.status == ScheduledStatus.PENDING) "Scheduled SMS cancelled." else "Removed.",
            )
        }
    }

    fun saveTemplate(
        id: Long = 0L,
        title: String,
        message: String,
        callType: CallTemplateType,
        setAsActive: Boolean,
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.saveTemplate(
                    id = id,
                    title = title,
                    message = message,
                    callType = callType,
                    setAsActive = setAsActive,
                )
            }
            _feedback.tryEmit("Template saved.")
        }
    }

    fun activateTemplate(template: SmsTemplateEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.activateTemplate(template)
            }
            _feedback.tryEmit("\"${template.title}\" set active for ${template.callType.label}.")
        }
    }

    fun deleteTemplate(template: SmsTemplateEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteTemplate(template)
            }
            _feedback.tryEmit("Template deleted.")
        }
    }

    fun setCallTypeEnabled(callType: CallTemplateType, enabled: Boolean) {
        viewModelScope.launch {
            repository.setCallTypeEnabled(callType, enabled)
        }
    }

    fun setFirstCallOnly(firstCallOnly: Boolean) {
        viewModelScope.launch {
            repository.setFirstCallOnly(firstCallOnly)
        }
    }

    fun resetFirstCallHistory() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.resetFirstCallHistory()
            }
            _feedback.tryEmit("First-call reply history cleared.")
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.clearLogs()
            }
            _feedback.tryEmit("SMS logs cleared.")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun updateProfile(userName: String, dailyLimit: Int, monthlyLimit: Int) {
        viewModelScope.launch {
            repository.setUserName(userName)
            repository.setLimits(dailyLimit, monthlyLimit)
            _feedback.tryEmit("Profile & limits updated.")
        }
    }

    private fun buildSevenDayBars(logs: List<SmsLogEntity>): List<DailyUsageBar> {
        val validLogs = logs.filter {
            it.status != SmsDeliveryStatus.SKIPPED_LIMIT && it.status != SmsDeliveryStatus.FAILED
        }
        val dayFormat = SimpleDateFormat("EEEEE", Locale.getDefault())
        val counts = mutableListOf<Pair<String, Int>>()

        for (daysAgo in 6 downTo 0) {
            val start = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val end = (start.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            val count = validLogs.count {
                it.timestampMillis in start.timeInMillis until end.timeInMillis
            }
            val label = dayFormat.format(start.time).uppercase(Locale.getDefault())
            counts += label to count
        }

        val maxCount = (counts.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
        return counts.mapIndexed { index, (label, count) ->
            DailyUsageBar(
                label = label,
                count = count,
                ratio = if (count == 0) 0.06f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.12f, 1f),
                isHighlighted = index == counts.lastIndex,
            )
        }
    }

    private fun buildThirtyDayBars(logs: List<SmsLogEntity>): List<DailyUsageBar> {
        val validLogs = logs.filter {
            it.status != SmsDeliveryStatus.SKIPPED_LIMIT && it.status != SmsDeliveryStatus.FAILED
        }
        val now = System.currentTimeMillis()
        val bucketMs = 4L * 24L * 60L * 60L * 1000L
        val labels = listOf("D1", "D5", "D9", "D13", "D17", "D21", "Now")
        val counts = (0 until 7).map { idx ->
            val reverseIdx = 6 - idx
            val end = now - reverseIdx * bucketMs
            val start = end - bucketMs
            val count = validLogs.count { it.timestampMillis in start until end }
            labels[idx] to count
        }

        val maxCount = (counts.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
        return counts.mapIndexed { index, (label, count) ->
            DailyUsageBar(
                label = label,
                count = count,
                ratio = if (count == 0) 0.06f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.12f, 1f),
                isHighlighted = index == counts.lastIndex,
            )
        }
    }

    fun clearAuthError() {
        _authState.update { it.copy(errorMessage = null) }
    }

    fun sendLoginOtp(email: String, onSuccess: () -> Unit) {
        val trimmed = email.trim()
        if (trimmed.isBlank()) {
            _authState.update { it.copy(errorMessage = "Please enter your email address") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val res = SparrowAuthApi.sendOtp(trimmed)
                _authState.update {
                    it.copy(
                        isLoading = false,
                        pendingEmail = res.email,
                        otpExpiryMinutes = res.expiryMinutes,
                    )
                }
                _feedback.tryEmit("OTP sent to ${res.email}")
                onSuccess()
            } catch (e: Exception) {
                _authState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to send OTP",
                    )
                }
            }
        }
    }

    fun verifyLoginOtp(
        otp: String,
        onVerified: (isRegistered: Boolean) -> Unit,
    ) {
        val email = _authState.value.pendingEmail
        if (email.isBlank() || otp.trim().length < 4) {
            _authState.update { it.copy(errorMessage = "Please enter the valid OTP code") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val deviceInfo = DeviceInfoCollector.collect(app)
                val cachedFcmToken = repository.getFcmToken().ifBlank { fetchFcmTokenOrNull().orEmpty() }
                if (cachedFcmToken.isNotBlank()) {
                    repository.saveFcmToken(cachedFcmToken)
                }
                val res = SparrowAuthApi.verifyOtp(
                    email = email,
                    otp = otp.trim(),
                    deviceInfo = deviceInfo,
                    fcmToken = cachedFcmToken.takeIf { it.isNotBlank() },
                )
                repository.saveAuthSession(res.token, res.user)
                _authState.update { it.copy(isLoading = false) }
                onVerified(res.isRegistered)
            } catch (e: Exception) {
                _authState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Invalid or expired OTP",
                    )
                }
            }
        }
    }

    fun completeUserProfile(
        name: String,
        dob: String,
        phoneNumber: String,
        gender: String,
        profilePhoto: String?,
        onCompleted: () -> Unit,
    ) {
        if (name.trim().length < 2) {
            _authState.update { it.copy(errorMessage = "Please enter your full name") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val token = repository.getSettingsSnapshot().authToken
                val updatedUser = SparrowAuthApi.completeProfile(
                    token = token,
                    name = name,
                    dob = dob,
                    phoneNumber = phoneNumber,
                    gender = gender,
                    profilePhoto = profilePhoto,
                )
                repository.saveAuthSession(token, updatedUser)
                _authState.update { it.copy(isLoading = false) }
                _feedback.tryEmit("Welcome, ${updatedUser.name}!")
                onCompleted()
            } catch (e: Exception) {
                _authState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to save profile",
                    )
                }
            }
        }
    }

    fun syncNotificationAndFcmToken(
        markSetupComplete: Boolean = true,
        onCompleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val fcmToken = fetchFcmTokenOrNull() ?: repository.getFcmToken()
                if (fcmToken.isNotBlank()) {
                    repository.saveFcmToken(fcmToken)
                    val authToken = repository.getSettingsSnapshot().authToken
                    if (authToken.isNotBlank()) {
                        val deviceInfo = DeviceInfoCollector.collect(app)
                        SparrowAuthApi.registerFcmToken(
                            token = authToken,
                            deviceInfo = deviceInfo,
                            fcmToken = fcmToken,
                        )
                    }
                } else {
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Could not fetch FCM token yet. Check internet & Google Play Services.",
                        )
                    }
                    return@launch
                }

                if (markSetupComplete) {
                    repository.setNotificationSetupCompleted(true)
                }
                _authState.update { it.copy(isLoading = false) }
                _feedback.tryEmit("Notification service enabled & FCM token synced.")
                onCompleted()
            } catch (e: Exception) {
                _authState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Failed to sync FCM token",
                    )
                }
            }
        }
    }

    fun skipNotificationSetup(onCompleted: () -> Unit) {
        viewModelScope.launch {
            syncFcmTokenInternal()
            repository.setNotificationSetupCompleted(true)
            onCompleted()
        }
    }

    fun syncFcmTokenSilentlyIfLoggedIn() {
        viewModelScope.launch {
            syncFcmTokenInternal()
        }
    }

    private suspend fun syncFcmTokenInternal() {
        val fcmToken = fetchFcmTokenOrNull() ?: repository.getFcmToken()
        if (fcmToken.isNotBlank()) {
            repository.saveFcmToken(fcmToken)
            val authToken = repository.getSettingsSnapshot().authToken
            if (authToken.isNotBlank()) {
                val deviceInfo = DeviceInfoCollector.collect(app)
                runCatching {
                    SparrowAuthApi.registerFcmToken(
                        token = authToken,
                        deviceInfo = deviceInfo,
                        fcmToken = fcmToken,
                    )
                }
            }
        }
    }

    private suspend fun fetchFcmTokenOrNull(): String? = suspendCancellableCoroutine { cont ->
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (cont.isActive) cont.resume(token?.takeIf { it.isNotBlank() })
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            val token = repository.getSettingsSnapshot().authToken
            if (token.isNotBlank()) {
                SparrowAuthApi.logout(token)
            }
            repository.clearAuthSession()
            _authState.value = AuthUiState()
            onLoggedOut()
        }
    }
}
