package com.ak.sparrow.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.util.Locale
import java.util.TimeZone

data class DeviceInfoPayload(
    val deviceId: String,
    val deviceName: String,
    val brand: String,
    val manufacturer: String,
    val model: String,
    val osName: String,
    val osVersion: String,
    val sdkInt: Int,
    val appVersion: String,
    val appBuild: String,
    val userAgent: String,
    val locale: String,
    val timezone: String,
)

object DeviceInfoCollector {
    @SuppressLint("HardwareIds")
    fun collect(context: Context): DeviceInfoPayload {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "unknown-android-device" }

        val deviceName = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            } else {
                null
            }
        }.getOrNull().orEmpty().ifBlank { "${Build.MANUFACTURER} ${Build.MODEL}".trim() }

        val pkgInfo = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()

        val appVersion = pkgInfo?.versionName ?: "1.0"
        val appBuild = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode.toString()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toString()
            }
        } else {
            "1"
        }

        val userAgent = System.getProperty("http.agent")
            ?: "SparrowAndroid/$appVersion (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})"

        return DeviceInfoPayload(
            deviceId = androidId,
            deviceName = deviceName,
            brand = Build.BRAND.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            osName = "Android",
            osVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            appVersion = appVersion,
            appBuild = appBuild,
            userAgent = userAgent,
            locale = Locale.getDefault().toLanguageTag(),
            timezone = TimeZone.getDefault().id,
        )
    }
}
