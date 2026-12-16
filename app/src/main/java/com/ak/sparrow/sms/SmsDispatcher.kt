package com.ak.sparrow.sms

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.model.SmsDeliveryStatus
import com.ak.sparrow.data.repository.SparrowRepository
import com.ak.sparrow.receiver.SmsStatusReceiver

data class SmsDispatchResult(
    val success: Boolean,
    val logId: Long,
    val message: String,
)

class SmsDispatcher(
    private val context: Context,
    private val repository: SparrowRepository,
) {
    suspend fun sendSms(
        phoneNumber: String,
        contactName: String?,
        message: String,
        category: SmsCategory,
        callType: CallTemplateType? = null,
    ): SmsDispatchResult {
        val cleanedNumber = phoneNumber.trim()
        val cleanedMessage = message.trim()
        if (cleanedNumber.isEmpty() || cleanedMessage.isEmpty()) {
            return SmsDispatchResult(false, -1L, "Phone number and message cannot be empty.")
        }

        if (!PermissionHelper.hasSendSmsPermission(context)) {
            val logId = repository.insertLog(
                phoneNumber = cleanedNumber,
                contactName = contactName,
                message = cleanedMessage,
                category = category,
                callType = callType,
                status = SmsDeliveryStatus.FAILED,
            )
            return SmsDispatchResult(false, logId, "Send SMS permission is required.")
        }

        val (allowed, limitError) = repository.canSendSmsNow()
        if (!allowed) {
            val logId = repository.insertLog(
                phoneNumber = cleanedNumber,
                contactName = contactName,
                message = cleanedMessage,
                category = category,
                callType = callType,
                status = SmsDeliveryStatus.SKIPPED_LIMIT,
            )
            return SmsDispatchResult(false, logId, limitError ?: "SMS limit reached.")
        }

        val resolvedName = contactName ?: CallLogHelper.resolveContactName(context, cleanedNumber)
        val logId = repository.insertLog(
            phoneNumber = cleanedNumber,
            contactName = resolvedName,
            message = cleanedMessage,
            category = category,
            callType = callType,
            status = SmsDeliveryStatus.PENDING,
        )

        return try {
            val smsManager = obtainSmsManager()
            val sentIntent = createStatusPendingIntent(
                action = SmsStatusReceiver.ACTION_SMS_SENT,
                logId = logId,
                requestCode = (logId * 2).toInt(),
            )
            val deliveredIntent = createStatusPendingIntent(
                action = SmsStatusReceiver.ACTION_SMS_DELIVERED,
                logId = logId,
                requestCode = (logId * 2 + 1).toInt(),
            )

            val parts = smsManager.divideMessage(cleanedMessage)
            if (parts.size > 1) {
                val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                    repeat(parts.size) { add(sentIntent) }
                }
                val deliveredIntents = ArrayList<PendingIntent>(parts.size).apply {
                    repeat(parts.size) { add(deliveredIntent) }
                }
                smsManager.sendMultipartTextMessage(
                    cleanedNumber,
                    null,
                    parts,
                    sentIntents,
                    deliveredIntents,
                )
            } else {
                smsManager.sendTextMessage(
                    cleanedNumber,
                    null,
                    cleanedMessage,
                    sentIntent,
                    deliveredIntent,
                )
            }
            SmsDispatchResult(true, logId, "SMS queued to $cleanedNumber")
        } catch (t: SecurityException) {
            repository.updateLogStatus(logId, SmsDeliveryStatus.FAILED)
            SmsDispatchResult(false, logId, "Missing SEND_SMS permission.")
        } catch (t: Exception) {
            repository.updateLogStatus(logId, SmsDeliveryStatus.FAILED)
            SmsDispatchResult(false, logId, t.message ?: "Failed to send SMS.")
        }
    }

    private fun obtainSmsManager(): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
    }

    private fun createStatusPendingIntent(
        action: String,
        logId: Long,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, SmsStatusReceiver::class.java).apply {
            this.action = action
            putExtra(SmsStatusReceiver.EXTRA_LOG_ID, logId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }
}
