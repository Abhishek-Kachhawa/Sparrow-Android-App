package com.ak.sparrow.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ak.sparrow.SparrowApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val app = context.applicationContext as? SparrowApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.container.repository.getSettingsSnapshot()
                if (settings.isServiceEnabled) {
                    app.container.serviceController.startServiceIfPermitted()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
