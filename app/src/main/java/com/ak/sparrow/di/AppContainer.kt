package com.ak.sparrow.di

import android.content.Context
import com.ak.sparrow.data.local.SparrowDatabase
import com.ak.sparrow.data.local.SparrowPreferences
import com.ak.sparrow.data.repository.SparrowRepository
import com.ak.sparrow.service.ServiceController
import com.ak.sparrow.sms.SmsDispatcher

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: SparrowDatabase by lazy {
        SparrowDatabase.getInstance(appContext)
    }

    val preferences: SparrowPreferences by lazy {
        SparrowPreferences(appContext)
    }

    val repository: SparrowRepository by lazy {
        SparrowRepository(
            smsLogDao = database.smsLogDao(),
            smsTemplateDao = database.smsTemplateDao(),
            scheduledSmsDao = database.scheduledSmsDao(),
            repliedCallerDao = database.repliedCallerDao(),
            preferences = preferences,
        )
    }

    val smsDispatcher: SmsDispatcher by lazy {
        SmsDispatcher(
            context = appContext,
            repository = repository,
        )
    }

    val serviceController: ServiceController by lazy {
        ServiceController(
            context = appContext,
            repository = repository,
        )
    }
}
