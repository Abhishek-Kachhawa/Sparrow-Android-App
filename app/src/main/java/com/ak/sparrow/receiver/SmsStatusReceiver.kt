package com.ak.sparrow.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ak.sparrow.SparrowApplication
import com.ak.sparrow.data.model.SmsDeliveryStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val logId = intent.getLongExtra(EXTRA_LOG_ID, -1L)
        if (logId <= 0L) return

        val app = context.applicationContext as? SparrowApplication ?: return
        val newStatus = when (action) {
            ACTION_SMS_SENT -> {
                if (resultCode == Activity.RESULT_OK) SmsDeliveryStatus.SENT else SmsDeliveryStatus.FAILED
            }
            ACTION_SMS_DELIVERED -> {
                if (resultCode == Activity.RESULT_OK) SmsDeliveryStatus.DELIVERED else SmsDeliveryStatus.FAILED
            }
            else -> return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.repository.updateLogStatus(logId, newStatus)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.ak.sparrow.SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.ak.sparrow.SMS_DELIVERED"
        const val EXTRA_LOG_ID = "extra_log_id"
    }
}
