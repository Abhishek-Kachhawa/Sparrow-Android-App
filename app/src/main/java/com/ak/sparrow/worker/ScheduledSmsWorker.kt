package com.ak.sparrow.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ak.sparrow.SparrowApplication
import com.ak.sparrow.data.model.ScheduledStatus
import com.ak.sparrow.data.model.SmsCategory

class ScheduledSmsWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val scheduleId = inputData.getLong(KEY_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return Result.failure()

        val app = applicationContext as? SparrowApplication ?: return Result.failure()
        val repository = app.container.repository
        val schedule = repository.getScheduleById(scheduleId) ?: return Result.success()

        if (schedule.status != ScheduledStatus.PENDING) {
            return Result.success()
        }

        val result = app.container.smsDispatcher.sendSms(
            phoneNumber = schedule.phoneNumber,
            contactName = schedule.contactName,
            message = schedule.message,
            category = SmsCategory.SCHEDULED,
        )

        repository.updateScheduleStatus(
            id = scheduleId,
            status = if (result.success) ScheduledStatus.SENT else ScheduledStatus.FAILED,
        )

        return Result.success()
    }

    companion object {
        const val KEY_SCHEDULE_ID = "schedule_id"
    }
}
