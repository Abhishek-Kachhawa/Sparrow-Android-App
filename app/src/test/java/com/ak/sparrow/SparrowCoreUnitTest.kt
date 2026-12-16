package com.ak.sparrow

import com.ak.sparrow.data.local.SparrowDatabase
import com.ak.sparrow.data.model.CallTemplateType
import com.ak.sparrow.data.model.UserSettings
import com.ak.sparrow.data.repository.SparrowRepository
import com.ak.sparrow.ui.viewmodel.SparrowUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparrowCoreUnitTest {

    @Test
    fun normalizeNumber_extractsLastTenDigits() {
        assertEquals("9820411892", SparrowRepository.normalizeNumber("+91 98204-11892"))
        assertEquals("9820411892", SparrowRepository.normalizeNumber("09820411892"))
        assertEquals("12345", SparrowRepository.normalizeNumber("12345"))
    }

    @Test
    fun defaultTemplates_coverEveryCallTypeWithActiveEntry() {
        val defaults = SparrowDatabase.defaultTemplates()
        CallTemplateType.entries.forEach { callType ->
            val forType = defaults.filter { it.callType == callType }
            assertTrue("Missing default template for $callType", forType.isNotEmpty())
            assertEquals("Expected 1 active template for $callType", 1, forType.count { it.isActive })
        }
    }

    @Test
    fun uiState_calculatesRemainingQuotasAndClampsZero() {
        val state = SparrowUiState(
            settings = UserSettings(dailyLimit = 500, monthlyLimit = 10_000),
            sentToday = 80,
            sentThisMonth = 1550,
        )
        assertEquals(420, state.dailyRemaining)
        assertEquals(8450, state.monthlyRemaining)

        val exceeded = SparrowUiState(
            settings = UserSettings(dailyLimit = 100, monthlyLimit = 200),
            sentToday = 150,
            sentThisMonth = 250,
        )
        assertEquals(0, exceeded.dailyRemaining)
        assertEquals(0, exceeded.monthlyRemaining)
    }
}
