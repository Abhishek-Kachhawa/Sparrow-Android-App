package com.ak.sparrow.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.CallLog
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import com.ak.sparrow.MainActivity
import com.ak.sparrow.R
import com.ak.sparrow.SparrowApplication
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.repository.SparrowRepository
import com.ak.sparrow.sms.CallLogHelper
import com.ak.sparrow.sms.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SparrowAutoReplyService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processMutex = Mutex()

    private var telephonyManager: TelephonyManager? = null
    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyPhoneStateListener: PhoneStateListener? = null
    private var callLogObserver: ContentObserver? = null

    @Volatile
    private var lastCallState: Int = TelephonyManager.CALL_STATE_IDLE

    @Volatile
    private var activeNumberHint: String? = null

    @Volatile
    private var serviceStartedAtMillis: Long = System.currentTimeMillis()

    @Volatile
    private var lastHandledSignature: String? = null

    @Volatile
    private var lastHandledAtMillis: Long = 0L

    override fun onCreate() {
        super.onCreate()
        serviceStartedAtMillis = System.currentTimeMillis()
        startForegroundSafely()
        registerCallMonitors()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafely()
        val hintedNumber = intent?.getStringExtra(EXTRA_PHONE_NUMBER_HINT)
        if (!hintedNumber.isNullOrBlank()) {
            activeNumberHint = hintedNumber
        }
        val hintedState = intent?.getStringExtra(EXTRA_STATE_HINT)
        if (hintedState != null) {
            when (hintedState) {
                TelephonyManager.EXTRA_STATE_RINGING -> {
                    lastCallState = TelephonyManager.CALL_STATE_RINGING
                }
                TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                    val prev = lastCallState
                    lastCallState = TelephonyManager.CALL_STATE_OFFHOOK
                    if (prev == TelephonyManager.CALL_STATE_RINGING) {
                        handleOngoingCall()
                    }
                }
                TelephonyManager.EXTRA_STATE_IDLE -> {
                    lastCallState = TelephonyManager.CALL_STATE_IDLE
                    handleCallEnded()
                }
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val app = application as? SparrowApplication ?: return
        serviceScope.launch {
            val settings = app.container.repository.getSettingsSnapshot()
            if (settings.isServiceEnabled) {
                app.container.serviceController.scheduleImmediateRecovery()
            }
        }
    }

    override fun onDestroy() {
        unregisterCallMonitors()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        val notification = buildServiceNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildServiceNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Sparrow Auto-Reply Active")
            .setContentText("Monitoring calls for automated SMS replies")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun registerCallMonitors() {
        val tm = getSystemService(TelephonyManager::class.java)
        telephonyManager = tm

        if (tm != null && PermissionHelper.isPermissionGranted(this, Manifest.permission.READ_PHONE_STATE)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        onTelephonyStateChanged(state, null)
                    }
                }
                telephonyCallback = callback
                runCatching {
                    tm.registerTelephonyCallback(mainExecutor, callback)
                }
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        onTelephonyStateChanged(state, phoneNumber)
                    }
                }
                legacyPhoneStateListener = listener
                @Suppress("DEPRECATION")
                runCatching {
                    tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                }
            }
        }

        if (PermissionHelper.isPermissionGranted(this, Manifest.permission.READ_CALL_LOG)) {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    super.onChange(selfChange)
                    handleCallEnded(delayMillis = 350L)
                }
            }
            callLogObserver = observer
            runCatching {
                contentResolver.registerContentObserver(
                    CallLog.Calls.CONTENT_URI,
                    true,
                    observer,
                )
            }
        }
    }

    private fun unregisterCallMonitors() {
        val tm = telephonyManager
        if (tm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let { cb ->
                    runCatching { tm.unregisterTelephonyCallback(cb) }
                }
            } else {
                @Suppress("DEPRECATION")
                legacyPhoneStateListener?.let { listener ->
                    runCatching { tm.listen(listener, PhoneStateListener.LISTEN_NONE) }
                }
            }
        }
        callLogObserver?.let { observer ->
            runCatching { contentResolver.unregisterContentObserver(observer) }
        }
        telephonyCallback = null
        legacyPhoneStateListener = null
        callLogObserver = null
    }

    private fun onTelephonyStateChanged(state: Int, phoneNumber: String?) {
        if (!phoneNumber.isNullOrBlank()) {
            activeNumberHint = phoneNumber
        }
        val previous = lastCallState
        lastCallState = state

        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (previous == TelephonyManager.CALL_STATE_RINGING) {
                    handleOngoingCall()
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (previous == TelephonyManager.CALL_STATE_RINGING || previous == TelephonyManager.CALL_STATE_OFFHOOK) {
                    handleCallEnded()
                }
            }
        }
    }

    private fun handleOngoingCall() {
        val number = activeNumberHint ?: return
        serviceScope.launch {
            processCallAutoReply(
                phoneNumber = number,
                contactName = null,
                callType = CallTemplateType.ONGOING,
            )
        }
    }

    private fun handleCallEnded(delayMillis: Long = 950L) {
        serviceScope.launch {
            delay(delayMillis)
            val entry = CallLogHelper.getLatestCallEntry(
                context = this@SparrowAutoReplyService,
                sinceMillis = maxOf(serviceStartedAtMillis - 10_000L, System.currentTimeMillis() - 90_000L),
            )
            val resolvedNumber = entry?.phoneNumber ?: activeNumberHint ?: return@launch
            val resolvedType = entry?.callType ?: CallTemplateType.INCOMING
            activeNumberHint = null

            processCallAutoReply(
                phoneNumber = resolvedNumber,
                contactName = entry?.cachedName,
                callType = resolvedType,
            )
        }
    }

    private suspend fun processCallAutoReply(
        phoneNumber: String,
        contactName: String?,
        callType: CallTemplateType,
    ) {
        processMutex.withLock {
            val app = application as? SparrowApplication ?: return
            val repository = app.container.repository
            val settings = repository.getSettingsSnapshot()

            if (!settings.isServiceEnabled) return
            if (!settings.enabledCallTypes.contains(callType)) return

            val normalized = SparrowRepository.normalizeNumber(phoneNumber)
            if (normalized.isEmpty()) return

            val now = System.currentTimeMillis()
            val signature = "$normalized|${callType.name}"
            if (signature == lastHandledSignature && (now - lastHandledAtMillis) < 15_000L) {
                return
            }

            if (settings.firstCallOnly && repository.hasAlreadyReplied(normalized)) {
                return
            }

            val activeTemplate = repository.getActiveTemplateForCallType(callType) ?: return

            lastHandledSignature = signature
            lastHandledAtMillis = now

            val result = app.container.smsDispatcher.sendSms(
                phoneNumber = phoneNumber,
                contactName = contactName,
                message = activeTemplate.message,
                category = SmsCategory.AUTO_REPLY,
                callType = callType,
            )

            if (result.success) {
                repository.markCallerReplied(normalized)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "sparrow_auto_reply"
        const val NOTIFICATION_ID = 4101
        const val EXTRA_PHONE_NUMBER_HINT = "extra_phone_number_hint"
        const val EXTRA_STATE_HINT = "extra_state_hint"
    }
}
