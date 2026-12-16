package com.ak.sparrow.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ak.sparrow.MainActivity
import com.ak.sparrow.R
import com.ak.sparrow.SparrowApplication
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.remote.DeviceInfoCollector
import com.ak.sparrow.data.remote.SparrowAuthApi
import com.ak.sparrow.sms.PermissionHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class SparrowFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = application as? SparrowApplication ?: return
        serviceScope.launch {
            app.container.repository.saveFcmToken(token)
            val authToken = app.container.repository.getSettingsSnapshot().authToken
            if (authToken.isNotBlank()) {
                val deviceInfo = DeviceInfoCollector.collect(app)
                runCatching {
                    SparrowAuthApi.registerFcmToken(
                        token = authToken,
                        deviceInfo = deviceInfo,
                        fcmToken = token,
                    )
                }
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val messageType = data["type"].orEmpty()

        if (messageType == TYPE_SEND_OTP || messageType == TYPE_SEND_SMS) {
            handleRemoteSmsDispatch(data = data, isOtp = messageType == TYPE_SEND_OTP)
            return
        }

        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: data["message"]
            ?: return

        showPushNotification(title = title, body = body)
    }

    private fun handleRemoteSmsDispatch(data: Map<String, String>, isOtp: Boolean) {
        val app = application as? SparrowApplication ?: return
        val dispatchId = data["dispatchId"].orEmpty()
        val phoneNumber = data["phoneNumber"].orEmpty().trim()
        val otpCode = data["otpCode"].orEmpty().trim()
        val digits = data["digits"].orEmpty().ifBlank { otpCode.length.toString() }
        val smsMessage = data["message"].orEmpty().trim().ifBlank {
            if (isOtp && otpCode.isNotEmpty()) {
                "<#> Dear User, $otpCode is your OTP for login at Sparrow. Valid for 10 minutes only. Do not share it with anyone. - Sparrow"
            } else {
                ""
            }
        }

        if (phoneNumber.isBlank() || smsMessage.isBlank()) {
            return
        }

        // Run synchronously inside FCM worker thread with timeout so Android keeps the
        // service alive until SmsManager queues the SMS even when app was terminated.
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(15_000L) {
                val settings = app.container.repository.getSettingsSnapshot()
                if (settings.authToken.isBlank()) {
                    showPushNotification(
                        title = "SMS Dispatch Skipped",
                        body = "Sign in to Sparrow to allow remote SMS dispatch.",
                    )
                    return@withTimeoutOrNull
                }

                val result = app.container.smsDispatcher.sendSms(
                    phoneNumber = phoneNumber,
                    contactName = null,
                    message = smsMessage,
                    category = if (isOtp) SmsCategory.OTP else SmsCategory.REMOTE_SMS,
                )

                val backendStatus = when {
                    result.success -> "SMS_SENT"
                    result.message.contains("limit", ignoreCase = true) -> "SKIPPED_LIMIT"
                    else -> "SMS_FAILED"
                }

                if (dispatchId.isNotBlank()) {
                    runCatching {
                        SparrowAuthApi.reportOtpDispatchStatus(
                            token = settings.authToken,
                            dispatchId = dispatchId,
                            status = backendStatus,
                            errorMessage = if (result.success) null else result.message,
                        )
                    }
                }

                if (result.success) {
                    if (isOtp) {
                        val codeLabel = if (otpCode.isNotBlank()) otpCode else "$digits-digit OTP"
                        showPushNotification(
                            title = "OTP Sent ($codeLabel)",
                            body = "Automatically sent $digits-digit OTP to $phoneNumber",
                        )
                    } else {
                        showPushNotification(
                            title = "SMS Sent to $phoneNumber",
                            body = smsMessage,
                        )
                    }
                } else {
                    showPushNotification(
                        title = if (isOtp) "OTP Dispatch Failed" else "SMS Dispatch Failed",
                        body = result.message,
                    )
                }
            }
        }
    }

    private fun showPushNotification(title: String, body: String) {
        if (!PermissionHelper.hasNotificationsPermission(this)) return

        val manager = getSystemService(NotificationManager::class.java) ?: return
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, PUSH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sparrow)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val notificationId = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        manager.notify(notificationId, notification)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val PUSH_CHANNEL_ID = "sparrow_push_notifications"
        const val TYPE_SEND_OTP = "SEND_OTP"
        const val TYPE_SEND_SMS = "SEND_SMS"
    }
}
