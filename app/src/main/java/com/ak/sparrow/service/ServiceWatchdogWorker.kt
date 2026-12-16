package com.ak.sparrow.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ak.sparrow.SparrowApplication

class ServiceWatchdogWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SparrowApplication ?: return Result.success()
        val settings = app.container.repository.getSettingsSnapshot()
        if (settings.isServiceEnabled) {
            app.container.serviceController.startServiceIfPermitted()
        }
        return Result.success()
    }
}
