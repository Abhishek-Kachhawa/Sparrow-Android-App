package com.ak.sparrow.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ScheduledStatus
import com.ak.sparrow.data.model.SmsDeliveryStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsLogDao {
    @Query("SELECT * FROM sms_logs ORDER BY timestampMillis DESC")
    fun observeAllLogs(): Flow<List<SmsLogEntity>>

    @Query("SELECT * FROM sms_logs WHERE timestampMillis >= :sinceMillis ORDER BY timestampMillis ASC")
    fun observeLogsSince(sinceMillis: Long): Flow<List<SmsLogEntity>>

    @Query("SELECT COUNT(*) FROM sms_logs WHERE timestampMillis >= :sinceMillis AND status != 'SKIPPED_LIMIT' AND status != 'FAILED'")
    fun observeSentCountSince(sinceMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM sms_logs WHERE timestampMillis >= :sinceMillis AND status != 'SKIPPED_LIMIT' AND status != 'FAILED'")
    suspend fun getSentCountSince(sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: SmsLogEntity): Long

    @Query("UPDATE sms_logs SET status = :status WHERE id = :logId")
    suspend fun updateStatus(logId: Long, status: SmsDeliveryStatus)

    @Query("DELETE FROM sms_logs")
    suspend fun clearAll()
}

@Dao
interface SmsTemplateDao {
    @Query("SELECT * FROM sms_templates ORDER BY isActive DESC, createdAtMillis DESC")
    fun observeAllTemplates(): Flow<List<SmsTemplateEntity>>

    @Query("SELECT * FROM sms_templates WHERE callType = :callType AND isActive = 1 LIMIT 1")
    suspend fun getActiveTemplateForType(callType: CallTemplateType): SmsTemplateEntity?

    @Query("SELECT COUNT(*) FROM sms_templates")
    suspend fun countTemplates(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: SmsTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<SmsTemplateEntity>)

    @Update
    suspend fun update(template: SmsTemplateEntity)

    @Delete
    suspend fun delete(template: SmsTemplateEntity)

    @Query("UPDATE sms_templates SET isActive = 0 WHERE callType = :callType")
    suspend fun deactivateAllForType(callType: CallTemplateType)

    @Query("UPDATE sms_templates SET isActive = 1 WHERE id = :templateId")
    suspend fun activateById(templateId: Long)

    @Transaction
    suspend fun setActiveTemplate(templateId: Long, callType: CallTemplateType) {
        deactivateAllForType(callType)
        activateById(templateId)
    }
}

@Dao
interface ScheduledSmsDao {
    @Query("SELECT * FROM scheduled_sms ORDER BY scheduledAtMillis ASC")
    fun observeAllSchedules(): Flow<List<ScheduledSmsEntity>>

    @Query("SELECT * FROM scheduled_sms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduledSmsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduledSmsEntity): Long

    @Query("UPDATE scheduled_sms SET workRequestId = :workId WHERE id = :id")
    suspend fun updateWorkRequestId(id: Long, workId: String)

    @Query("UPDATE scheduled_sms SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: ScheduledStatus)

    @Delete
    suspend fun delete(schedule: ScheduledSmsEntity)
}

@Dao
interface RepliedCallerDao {
    @Query("SELECT * FROM replied_callers WHERE normalizedNumber = :number LIMIT 1")
    suspend fun getByNumber(number: String): RepliedCallerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(caller: RepliedCallerEntity)

    @Query("DELETE FROM replied_callers")
    suspend fun clearAll()
}
