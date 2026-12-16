package com.ak.sparrow.data.repository

import com.ak.sparrow.data.local.RepliedCallerDao
import com.ak.sparrow.data.local.RepliedCallerEntity
import com.ak.sparrow.data.local.ScheduledSmsDao
import com.ak.sparrow.data.local.ScheduledSmsEntity
import com.ak.sparrow.data.local.SmsLogDao
import com.ak.sparrow.data.local.SmsLogEntity
import com.ak.sparrow.data.local.SmsTemplateDao
import com.ak.sparrow.data.local.SmsTemplateEntity
import com.ak.sparrow.data.local.SparrowDatabase
import com.ak.sparrow.data.local.SparrowPreferences
import com.ak.sparrow.data.model.AuthUser
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ScheduledStatus
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.model.SmsDeliveryStatus
import com.ak.sparrow.data.model.ThemeMode
import com.ak.sparrow.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class SparrowRepository(
    private val smsLogDao: SmsLogDao,
    private val smsTemplateDao: SmsTemplateDao,
    private val scheduledSmsDao: ScheduledSmsDao,
    private val repliedCallerDao: RepliedCallerDao,
    private val preferences: SparrowPreferences,
) {
    val userSettings: Flow<UserSettings> = preferences.userSettings
    val allLogs: Flow<List<SmsLogEntity>> = smsLogDao.observeAllLogs()
    val allTemplates: Flow<List<SmsTemplateEntity>> = smsTemplateDao.observeAllTemplates()
    val allSchedules: Flow<List<ScheduledSmsEntity>> = scheduledSmsDao.observeAllSchedules()

    fun observeSentTodayCount(): Flow<Int> = smsLogDao.observeSentCountSince(startOfTodayMillis())

    fun observeSentThisMonthCount(): Flow<Int> = smsLogDao.observeSentCountSince(startOfMonthMillis())

    fun observeLogsLast30Days(): Flow<List<SmsLogEntity>> {
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        return smsLogDao.observeLogsSince(thirtyDaysAgo)
    }

    suspend fun getSettingsSnapshot(): UserSettings = preferences.getSnapshot()

    suspend fun ensureSeeded() {
        if (smsTemplateDao.countTemplates() == 0) {
            smsTemplateDao.insertAll(SparrowDatabase.defaultTemplates())
        }
    }

    suspend fun getQuotaSnapshot(): Pair<Int, Int> {
        val today = smsLogDao.getSentCountSince(startOfTodayMillis())
        val month = smsLogDao.getSentCountSince(startOfMonthMillis())
        return today to month
    }

    suspend fun canSendSmsNow(): Pair<Boolean, String?> {
        val settings = preferences.getSnapshot()
        val (sentToday, sentMonth) = getQuotaSnapshot()
        return when {
            sentToday >= settings.dailyLimit -> false to "Daily SMS limit reached ($sentToday/${settings.dailyLimit})"
            sentMonth >= settings.monthlyLimit -> false to "Monthly SMS limit reached ($sentMonth/${settings.monthlyLimit})"
            else -> true to null
        }
    }

    suspend fun insertLog(
        phoneNumber: String,
        contactName: String?,
        message: String,
        category: SmsCategory,
        callType: CallTemplateType? = null,
        status: SmsDeliveryStatus = SmsDeliveryStatus.PENDING,
    ): Long {
        return smsLogDao.insert(
            SmsLogEntity(
                phoneNumber = phoneNumber,
                contactName = contactName,
                message = message,
                category = category,
                callType = callType,
                status = status,
                timestampMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateLogStatus(logId: Long, status: SmsDeliveryStatus) {
        smsLogDao.updateStatus(logId, status)
    }

    suspend fun clearLogs() {
        smsLogDao.clearAll()
    }

    suspend fun getActiveTemplateForCallType(callType: CallTemplateType): SmsTemplateEntity? {
        ensureSeeded()
        return smsTemplateDao.getActiveTemplateForType(callType)
    }

    suspend fun saveTemplate(
        id: Long = 0L,
        title: String,
        message: String,
        callType: CallTemplateType,
        setAsActive: Boolean,
    ) {
        val trimmedTitle = title.trim()
        val trimmedMessage = message.trim()
        if (trimmedTitle.isEmpty() || trimmedMessage.isEmpty()) return

        if (id == 0L) {
            val insertedId = smsTemplateDao.insert(
                SmsTemplateEntity(
                    title = trimmedTitle,
                    message = trimmedMessage,
                    callType = callType,
                    isActive = false,
                    isDefault = false,
                ),
            )
            if (setAsActive) {
                smsTemplateDao.setActiveTemplate(insertedId, callType)
            }
        } else {
            smsTemplateDao.update(
                SmsTemplateEntity(
                    id = id,
                    title = trimmedTitle,
                    message = trimmedMessage,
                    callType = callType,
                    isActive = setAsActive,
                    isDefault = false,
                ),
            )
            if (setAsActive) {
                smsTemplateDao.setActiveTemplate(id, callType)
            }
        }
    }

    suspend fun activateTemplate(template: SmsTemplateEntity) {
        smsTemplateDao.setActiveTemplate(template.id, template.callType)
    }

    suspend fun deleteTemplate(template: SmsTemplateEntity) {
        smsTemplateDao.delete(template)
    }

    suspend fun hasAlreadyReplied(phoneNumber: String): Boolean {
        val normalized = normalizeNumber(phoneNumber)
        if (normalized.isEmpty()) return false
        return repliedCallerDao.getByNumber(normalized) != null
    }

    suspend fun markCallerReplied(phoneNumber: String) {
        val normalized = normalizeNumber(phoneNumber)
        if (normalized.isEmpty()) return
        val existing = repliedCallerDao.getByNumber(normalized)
        repliedCallerDao.upsert(
            RepliedCallerEntity(
                normalizedNumber = normalized,
                lastRepliedAtMillis = System.currentTimeMillis(),
                replyCount = (existing?.replyCount ?: 0) + 1,
            ),
        )
    }

    suspend fun resetFirstCallHistory() {
        repliedCallerDao.clearAll()
    }

    suspend fun createSchedule(
        phoneNumber: String,
        contactName: String?,
        message: String,
        scheduledAtMillis: Long,
    ): Long {
        return scheduledSmsDao.insert(
            ScheduledSmsEntity(
                phoneNumber = phoneNumber,
                contactName = contactName,
                message = message,
                scheduledAtMillis = scheduledAtMillis,
                status = ScheduledStatus.PENDING,
            ),
        )
    }

    suspend fun attachWorkRequestId(scheduleId: Long, workId: String) {
        scheduledSmsDao.updateWorkRequestId(scheduleId, workId)
    }

    suspend fun getScheduleById(id: Long): ScheduledSmsEntity? = scheduledSmsDao.getById(id)

    suspend fun updateScheduleStatus(id: Long, status: ScheduledStatus) {
        scheduledSmsDao.updateStatus(id, status)
    }

    suspend fun deleteSchedule(schedule: ScheduledSmsEntity) {
        scheduledSmsDao.delete(schedule)
    }

    suspend fun setServiceEnabled(enabled: Boolean) = preferences.setServiceEnabled(enabled)
    suspend fun setOnboardingCompleted(completed: Boolean) = preferences.setOnboardingCompleted(completed)
    suspend fun setNotificationSetupCompleted(completed: Boolean) =
        preferences.setNotificationSetupCompleted(completed)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setUserName(name: String) = preferences.setUserName(name)
    suspend fun setLimits(daily: Int, monthly: Int) = preferences.setLimits(daily, monthly)
    suspend fun setFirstCallOnly(firstCallOnly: Boolean) = preferences.setFirstCallOnly(firstCallOnly)
    suspend fun setCallTypeEnabled(callType: CallTemplateType, enabled: Boolean) =
        preferences.setCallTypeEnabled(callType, enabled)
    suspend fun saveAuthSession(token: String, user: AuthUser) = preferences.saveAuthSession(token, user)
    suspend fun clearAuthSession() = preferences.clearAuthSession()
    suspend fun saveFcmToken(token: String) = preferences.saveFcmToken(token)
    suspend fun getFcmToken(): String = preferences.getFcmToken()

    companion object {
        fun normalizeNumber(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return if (digits.length > 10) digits.takeLast(10) else digits
        }

        fun startOfTodayMillis(): Long {
            return Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun startOfMonthMillis(): Long {
            return Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
    }
}
