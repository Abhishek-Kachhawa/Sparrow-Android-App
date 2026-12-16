package com.ak.sparrow.data.remote

import com.ak.sparrow.data.model.AuthUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class SendOtpResponse(
    val email: String,
    val expiryMinutes: Int,
)

data class VerifyOtpResponse(
    val token: String,
    val isRegistered: Boolean,
    val user: AuthUser,
)

class ApiException(message: String, val statusCode: Int = 500) : Exception(message)

object SparrowAuthApi {
    private const val BASE_URL = "https://sparrow-backend-1-yc78.onrender.com/api/v1"

    suspend fun sendOtp(email: String): SendOtpResponse = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("email", email.trim())
        }
        val json = request(method = "POST", path = "/auth/send-otp", body = body)
        val data = json.getJSONObject("data")
        SendOtpResponse(
            email = data.getString("email"),
            expiryMinutes = data.optInt("expiryMinutes", 5),
        )
    }

    suspend fun verifyOtp(
        email: String,
        otp: String,
        deviceInfo: DeviceInfoPayload,
        fcmToken: String? = null,
    ): VerifyOtpResponse = withContext(Dispatchers.IO) {
        val deviceJson = deviceInfoToJson(deviceInfo, fcmToken)
        val body = JSONObject().apply {
            put("email", email.trim())
            put("otp", otp.trim())
            put("deviceInfo", deviceJson)
        }
        val json = request(method = "POST", path = "/auth/verify-otp", body = body)
        val data = json.getJSONObject("data")
        val user = parseUser(data.getJSONObject("user"))
        VerifyOtpResponse(
            token = data.getString("token"),
            isRegistered = data.optBoolean("isRegistered", user.isRegistered),
            user = user,
        )
    }

    suspend fun registerFcmToken(
        token: String,
        deviceInfo: DeviceInfoPayload,
        fcmToken: String,
    ) = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("deviceId", deviceInfo.deviceId)
            put("fcmToken", fcmToken.trim())
            put("deviceInfo", deviceInfoToJson(deviceInfo, fcmToken))
        }
        request(
            method = "POST",
            path = "/auth/fcm-token",
            body = body,
            token = token,
        )
    }

    suspend fun reportOtpDispatchStatus(
        token: String,
        dispatchId: String,
        status: String,
        errorMessage: String? = null,
    ) = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("status", status)
            if (!errorMessage.isNullOrBlank()) {
                put("errorMessage", errorMessage.take(490))
            }
        }
        request(
            method = "POST",
            path = "/otp/dispatch/$dispatchId/status",
            body = body,
            token = token,
        )
    }

    private fun deviceInfoToJson(
        deviceInfo: DeviceInfoPayload,
        fcmToken: String? = null,
    ): JSONObject {
        return JSONObject().apply {
            put("deviceId", deviceInfo.deviceId)
            put("deviceName", deviceInfo.deviceName)
            put("brand", deviceInfo.brand)
            put("manufacturer", deviceInfo.manufacturer)
            put("model", deviceInfo.model)
            put("osName", deviceInfo.osName)
            put("osVersion", deviceInfo.osVersion)
            put("sdkInt", deviceInfo.sdkInt)
            put("appVersion", deviceInfo.appVersion)
            put("appBuild", deviceInfo.appBuild)
            put("userAgent", deviceInfo.userAgent)
            put("locale", deviceInfo.locale)
            put("timezone", deviceInfo.timezone)
            if (!fcmToken.isNullOrBlank()) {
                put("fcmToken", fcmToken.trim())
            }
        }
    }

    suspend fun completeProfile(
        token: String,
        name: String,
        dob: String,
        phoneNumber: String,
        gender: String,
        profilePhoto: String?,
    ): AuthUser = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("name", name.trim())
            if (dob.isNotBlank()) put("dob", dob.trim())
            if (phoneNumber.isNotBlank()) put("phoneNumber", phoneNumber.trim())
            if (gender.isNotBlank()) put("gender", gender.trim())
            if (!profilePhoto.isNullOrBlank()) put("profilePhoto", profilePhoto)
        }
        val json = request(
            method = "POST",
            path = "/auth/complete-profile",
            body = body,
            token = token,
        )
        val data = json.getJSONObject("data")
        parseUser(data.getJSONObject("user"))
    }

    suspend fun logout(token: String) = withContext(Dispatchers.IO) {
        runCatching {
            request(method = "POST", path = "/auth/logout", body = JSONObject(), token = token)
        }
    }

    private fun parseUser(obj: JSONObject): AuthUser {
        val rawDob = if (obj.isNull("dob")) "" else obj.optString("dob", "")
        val formattedDob = if (rawDob.length >= 10) rawDob.substring(0, 10) else rawDob
        return AuthUser(
            id = obj.optString("id", ""),
            name = if (obj.isNull("name")) "" else obj.optString("name", ""),
            email = obj.optString("email", ""),
            isRegistered = obj.optBoolean("is_registered", false),
            dob = formattedDob,
            phoneNumber = if (obj.isNull("phone_number")) "" else obj.optString("phone_number", ""),
            gender = if (obj.isNull("gender")) "" else obj.optString("gender", ""),
            profilePhoto = if (obj.isNull("profile_photo")) null else obj.optString("profile_photo", ""),
        )
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        token: String? = null,
    ): JSONObject {
        val url = URL("$BASE_URL$path")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 30_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                doOutput = true
            }
        }

        try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            }.orEmpty()

            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (code !in 200..299) {
                val msg = json?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: "Request failed (HTTP $code)"
                throw ApiException(msg, code)
            }
            return json ?: JSONObject()
        } finally {
            conn.disconnect()
        }
    }
}
