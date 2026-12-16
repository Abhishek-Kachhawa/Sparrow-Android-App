package com.ak.sparrow.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.ak.sparrow.SparrowApplication
import com.ak.sparrow.service.SparrowAutoReplyService
import com.ak.sparrow.sms.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PhoneStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val app = context.applicationContext as? SparrowApplication ?: return
        val stateExtra = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        @Suppress("DEPRECATION")
        val numberExtra = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.repository.getSettingsSnapshot()
                if (settings.isServiceEnabled && PermissionHelper.hasAutoReplyCorePermissions(context)) {
                    val serviceIntent = Intent(context, SparrowAutoReplyService::class.java).apply {
                        putExtra(SparrowAutoReplyService.EXTRA_STATE_HINT, stateExtra)
                        if (!numberExtra.isNullOrBlank()) {
                            putExtra(SparrowAutoReplyService.EXTRA_PHONE_NUMBER_HINT, numberExtra)
                        }
                    }
                    runCatching {
                        ContextCompat.startForegroundService(context, serviceIntent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
