package com.ak.sparrow.data.model

enum class CallTemplateType(val label: String, val shortLabel: String) {
    MISSED("Missed Call", "Missed"),
    INCOMING("Incoming Call", "Incoming"),
    ONGOING("Ongoing Call", "Ongoing"),
    OUTGOING("Outgoing Call", "Outgoing"),
}

enum class SmsCategory(val label: String) {
    AUTO_REPLY("Auto-Reply"),
    OTP("OTP"),
    SCHEDULED("Scheduled"),
    REMOTE_SMS("Remote SMS"),
}

enum class SmsDeliveryStatus(val label: String) {
    PENDING("Sending"),
    SENT("Sent"),
    DELIVERED("Delivered"),
    FAILED("Failed"),
    SKIPPED_LIMIT("Limit Reached"),
}

enum class ScheduledStatus(val label: String) {
    PENDING("Scheduled"),
    SENT("Sent"),
    CANCELLED("Cancelled"),
    FAILED("Failed"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class DailyUsageBar(
    val label: String,
    val count: Int,
    val ratio: Float,
    val isHighlighted: Boolean = false,
)

data class ContactItem(
    val name: String,
    val phoneNumber: String,
)

data class PermissionItemState(
    val id: String,
    val title: String,
    val description: String,
    val manifestPermission: String?,
    val isGranted: Boolean,
    val isBatteryOptimization: Boolean = false,
)

data class AuthUser(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val isRegistered: Boolean = false,
    val dob: String = "",
    val phoneNumber: String = "",
    val gender: String = "",
    val profilePhoto: String? = null,
)

data class UserSettings(
    val isServiceEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val notificationSetupCompleted: Boolean = false,
    val fcmToken: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val userName: String = "Arjun Mehta",
    val authToken: String = "",
    val authUser: AuthUser = AuthUser(),
    val dailyLimit: Int = 500,
    val monthlyLimit: Int = 10_000,
    val firstCallOnly: Boolean = true,
    val enabledCallTypes: Set<CallTemplateType> = setOf(
        CallTemplateType.MISSED,
        CallTemplateType.INCOMING,
        CallTemplateType.ONGOING,
        CallTemplateType.OUTGOING,
    ),
)
