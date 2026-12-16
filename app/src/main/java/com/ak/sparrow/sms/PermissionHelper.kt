package com.ak.sparrow.sms

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ak.sparrow.data.model.PermissionItemState

object PermissionHelper {

    fun isPermissionGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun hasAutoReplyCorePermissions(context: Context): Boolean {
        val core = listOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS,
        )
        return core.all { isPermissionGranted(context, it) }
    }

    fun hasSendSmsPermission(context: Context): Boolean =
        isPermissionGranted(context, Manifest.permission.SEND_SMS)

    fun hasContactsPermission(context: Context): Boolean =
        isPermissionGranted(context, Manifest.permission.READ_CONTACTS)

    fun hasNotificationsPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }

    fun requiredServicePermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        return permissions.toTypedArray()
    }

    fun allRuntimePermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }
        return permissions.toTypedArray()
    }

    fun buildPermissionList(context: Context): List<PermissionItemState> {
        val items = mutableListOf(
            PermissionItemState(
                id = "phone_state",
                title = "Phone State",
                description = "Detect incoming, outgoing, ongoing, and ended calls.",
                manifestPermission = Manifest.permission.READ_PHONE_STATE,
                isGranted = isPermissionGranted(context, Manifest.permission.READ_PHONE_STATE),
            ),
            PermissionItemState(
                id = "call_log",
                title = "Call Logs",
                description = "Identify caller numbers and missed/incoming/outgoing call types.",
                manifestPermission = Manifest.permission.READ_CALL_LOG,
                isGranted = isPermissionGranted(context, Manifest.permission.READ_CALL_LOG),
            ),
            PermissionItemState(
                id = "send_sms",
                title = "Send SMS",
                description = "Dispatch auto-replies, OTP codes, and scheduled messages.",
                manifestPermission = Manifest.permission.SEND_SMS,
                isGranted = isPermissionGranted(context, Manifest.permission.SEND_SMS),
            ),
            PermissionItemState(
                id = "contacts",
                title = "Contacts",
                description = "Pick contacts when scheduling SMS and resolve caller names in logs.",
                manifestPermission = Manifest.permission.READ_CONTACTS,
                isGranted = isPermissionGranted(context, Manifest.permission.READ_CONTACTS),
            ),
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            items += PermissionItemState(
                id = "notifications",
                title = "Notifications",
                description = "Keep the persistent background auto-SMS service active.",
                manifestPermission = Manifest.permission.POST_NOTIFICATIONS,
                isGranted = hasNotificationsPermission(context),
            )
        }

        items += PermissionItemState(
            id = "battery",
            title = "Unrestricted Battery",
            description = "Prevent Android from stopping Sparrow after clearing recent apps.",
            manifestPermission = null,
            isGranted = isIgnoringBatteryOptimizations(context),
            isBatteryOptimization = true,
        )

        return items
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { openAppSettings(context) }
    }
}
