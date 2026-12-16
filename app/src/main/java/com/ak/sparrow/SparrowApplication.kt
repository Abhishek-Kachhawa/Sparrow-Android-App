package com.ak.sparrow

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.ak.sparrow.data.remote.DeviceInfoCollector
import com.ak.sparrow.data.remote.SparrowAuthApi
import com.ak.sparrow.di.AppContainer
import com.ak.sparrow.service.SparrowAutoReplyService
import com.ak.sparrow.service.SparrowFirebaseMessagingService
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SparrowApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
        syncFcmToken()

        appScope.launch {
            container.repository.ensureSeeded()
            val settings = container.repository.getSettingsSnapshot()
            if (settings.isServiceEnabled) {
                container.serviceController.startServiceIfPermitted()
            }
        }
    }

    private fun syncFcmToken() {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    appScope.launch {
                        container.repository.saveFcmToken(token)
                        val authToken = container.repository.getSettingsSnapshot().authToken
                        if (authToken.isNotBlank()) {
                            val deviceInfo = DeviceInfoCollector.collect(this@SparrowApplication)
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
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val serviceChannel = NotificationChannel(
                SparrowAutoReplyService.CHANNEL_ID,
                "Sparrow Auto-SMS Service",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps call monitoring active for automated SMS replies."
                setShowBadge(false)
            }
            val pushChannel = NotificationChannel(
                SparrowFirebaseMessagingService.PUSH_CHANNEL_ID,
                "Sparrow Notifications",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts and updates sent to Sparrow."
                enableVibration(true)
            }
            manager.createNotificationChannel(serviceChannel)
            manager.createNotificationChannel(pushChannel)
        }
    }
}
