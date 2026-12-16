package com.ak.sparrow.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.ak.sparrow.data.model.CallTemplateType

@Database(
    entities = [
        SmsLogEntity::class,
        SmsTemplateEntity::class,
        ScheduledSmsEntity::class,
        RepliedCallerEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(SparrowTypeConverters::class)
abstract class SparrowDatabase : RoomDatabase() {
    abstract fun smsLogDao(): SmsLogDao
    abstract fun smsTemplateDao(): SmsTemplateDao
    abstract fun scheduledSmsDao(): ScheduledSmsDao
    abstract fun repliedCallerDao(): RepliedCallerDao

    companion object {
        @Volatile
        private var INSTANCE: SparrowDatabase? = null

        fun getInstance(context: Context): SparrowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SparrowDatabase::class.java,
                    "sparrow_database.db",
                ).build().also { INSTANCE = it }
            }
        }

        fun defaultTemplates(): List<SmsTemplateEntity> = listOf(
            SmsTemplateEntity(
                title = "Missed Call Callback",
                message = "Hi! Sorry I missed your call. I'm away from my phone right now—I'll call you back shortly.",
                callType = CallTemplateType.MISSED,
                isActive = true,
                isDefault = true,
            ),
            SmsTemplateEntity(
                title = "In Meeting",
                message = "Hi! I'm currently in a meeting and couldn't pick up. Will reach back as soon as I'm free.",
                callType = CallTemplateType.MISSED,
                isActive = false,
                isDefault = true,
            ),
            SmsTemplateEntity(
                title = "First Call Greeting",
                message = "Thanks for calling! Glad we connected—feel free to reply here anytime.",
                callType = CallTemplateType.INCOMING,
                isActive = true,
                isDefault = true,
            ),
            SmsTemplateEntity(
                title = "Busy on Call",
                message = "I'm currently on another call. I'll get back to you right after this conversation.",
                callType = CallTemplateType.ONGOING,
                isActive = true,
                isDefault = true,
            ),
            SmsTemplateEntity(
                title = "Follow-Up Note",
                message = "Thanks for speaking with me just now! Let me know if you need anything else.",
                callType = CallTemplateType.OUTGOING,
                isActive = true,
                isDefault = true,
            ),
        )
    }
}
