package com.ak.sparrow.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ak.sparrow.data.repository.SparrowRepository
import com.ak.sparrow.sms.PermissionHelper
import java.util.concurrent.TimeUnit

class ServiceController(
    private val context: Context,
    private val repository: SparrowRepository,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    suspend fun setServiceEnabled(enabled: Boolean): Boolean {
        if (enabled && !PermissionHelper.hasAutoReplyCorePermissions(context)) {
            repository.setServiceEnabled(false)
            stopService()
            return false
        }

        repository.setServiceEnabled(enabled)
        if (enabled) {
            startService()
            scheduleWatchdog()
        } else {
            stopService()
            cancelWatchdog()
        }
        return true
    }

    fun startServiceIfPermitted(): Boolean {
        if (!PermissionHelper.hasAutoReplyCorePermissions(context)) {
            return false
        }
        startService()
        scheduleWatchdog()
        return true
    }

    private fun startService() {
        val intent = Intent(context, SparrowAutoReplyService::class.java)
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private fun stopService() {
        val intent = Intent(context, SparrowAutoReplyService::class.java)
        context.stopService(intent)
    }

    private fun scheduleWatchdog() {
        val periodicRequest = PeriodicWorkRequestBuilder<ServiceWatchdogWorker>(
            15,
            TimeUnit.MINUTES,
        ).build()

        workManager.enqueueUniquePeriodicWork(
            WATCHDOG_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest,
        )
    }

    private fun cancelWatchdog() {
        workManager.cancelUniqueWork(WATCHDOG_PERIODIC_WORK)
        workManager.cancelUniqueWork(WATCHDOG_IMMEDIATE_WORK)
    }

    fun scheduleImmediateRecovery() {
        val immediate = OneTimeWorkRequestBuilder<ServiceWatchdogWorker>()
            .setInitialDelay(2, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            WATCHDOG_IMMEDIATE_WORK,
            ExistingWorkPolicy.REPLACE,
            immediate,
        )
    }

    companion object {
        private const val WATCHDOG_PERIODIC_WORK = "sparrow_service_watchdog_periodic"
        private const val WATCHDOG_IMMEDIATE_WORK = "sparrow_service_watchdog_immediate"
    }
}
