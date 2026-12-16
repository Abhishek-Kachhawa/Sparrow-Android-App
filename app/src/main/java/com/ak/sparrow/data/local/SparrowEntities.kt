package com.ak.sparrow.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.ScheduledStatus
import com.ak.sparrow.data.model.SmsCategory
import com.ak.sparrow.data.model.SmsDeliveryStatus

@Entity(tableName = "sms_logs")
data class SmsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneNumber: String,
    val contactName: String?,
    val message: String,
    val category: SmsCategory,
    val callType: CallTemplateType? = null,
    val status: SmsDeliveryStatus = SmsDeliveryStatus.PENDING,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sms_templates")
data class SmsTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val callType: CallTemplateType,
    val isActive: Boolean = false,
    val isDefault: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "scheduled_sms")
data class ScheduledSmsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneNumber: String,
    val contactName: String?,
    val message: String,
    val scheduledAtMillis: Long,
    val status: ScheduledStatus = ScheduledStatus.PENDING,
    val workRequestId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "replied_callers")
data class RepliedCallerEntity(
    @PrimaryKey val normalizedNumber: String,
    val lastRepliedAtMillis: Long,
    val replyCount: Int = 1,
)

class SparrowTypeConverters {
    @TypeConverter
    fun fromCallTemplateType(value: CallTemplateType?): String? = value?.name

    @TypeConverter
    fun toCallTemplateType(value: String?): CallTemplateType? =
        value?.let { runCatching { CallTemplateType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromSmsCategory(value: SmsCategory): String = value.name

    @TypeConverter
    fun toSmsCategory(value: String): SmsCategory =
        runCatching { SmsCategory.valueOf(value) }.getOrDefault(SmsCategory.AUTO_REPLY)

    @TypeConverter
    fun fromSmsDeliveryStatus(value: SmsDeliveryStatus): String = value.name

    @TypeConverter
    fun toSmsDeliveryStatus(value: String): SmsDeliveryStatus =
        runCatching { SmsDeliveryStatus.valueOf(value) }.getOrDefault(SmsDeliveryStatus.PENDING)

    @TypeConverter
    fun fromScheduledStatus(value: ScheduledStatus): String = value.name

    @TypeConverter
    fun toScheduledStatus(value: String): ScheduledStatus =
        runCatching { ScheduledStatus.valueOf(value) }.getOrDefault(ScheduledStatus.PENDING)
}
