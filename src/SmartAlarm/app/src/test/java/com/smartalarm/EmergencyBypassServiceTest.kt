package com.smartalarm

import com.smartalarm.domain.model.BypassAttemptResult
import com.smartalarm.domain.model.BypassLockoutState
import com.smartalarm.domain.repository.SecurityPreferencesRepository
import com.smartalarm.domain.repository.StoredPasswordRecord
import com.smartalarm.domain.service.DefaultEmergencyBypassService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyBypassServiceTest {

    private class FakeSecurityRepo : SecurityPreferencesRepository {
        private var record: StoredPasswordRecord? = null
        private var lockout = BypassLockoutState()
        override fun getPasswordRecord(): StoredPasswordRecord? = record
        override fun savePasswordRecord(record: StoredPasswordRecord) { this.record = record }
        override fun getLockoutState(): BypassLockoutState = lockout
        override fun saveLockoutState(state: BypassLockoutState) { lockout = state }
    }

    @Test
    fun `complexity validation enforces all criteria`() {
        val service = DefaultEmergencyBypassService(FakeSecurityRepo())
        assertFalse(service.validatePasswordComplexity("weak").isValid)
        assertFalse(service.validatePasswordComplexity("NoDigits!").isValid)
        assertFalse(service.validatePasswordComplexity("noupper1!").isValid)
        assertFalse(service.validatePasswordComplexity("NoSpecial1").isValid)
        assertTrue(service.validatePasswordComplexity("WakeUp!2026").isValid)
    }

    @Test
    fun `three failures trigger progressive lockout and valid password resets after expiry`() {
        var nowMillis = 1_000_000L
        val service = DefaultEmergencyBypassService(FakeSecurityRepo(), clockMillis = { nowMillis })
        assertTrue(service.setMasterPassword("WakeUp!2026").isValid)

        assertEquals(BypassAttemptResult.InvalidPassword(2), service.verifyAttempt("wrong1"))
        assertEquals(BypassAttemptResult.InvalidPassword(1), service.verifyAttempt("wrong2"))
        assertEquals(BypassAttemptResult.LockedOut(15L), service.verifyAttempt("wrong3"))

        nowMillis += 5_000L
        assertEquals(BypassAttemptResult.LockedOut(10L), service.verifyAttempt("WakeUp!2026"))

        nowMillis += 11_000L
        assertEquals(BypassAttemptResult.Authenticated, service.verifyAttempt("WakeUp!2026"))
        assertEquals(0, service.getLockoutState().lockoutTier)
    }

    @Test
    fun `second lockout tier escalates to 30 seconds`() {
        var nowMillis = 1_000_000L
        val service = DefaultEmergencyBypassService(FakeSecurityRepo(), clockMillis = { nowMillis })
        service.setMasterPassword("WakeUp!2026")

        service.verifyAttempt("bad")
        service.verifyAttempt("bad")
        assertEquals(BypassAttemptResult.LockedOut(15L), service.verifyAttempt("bad"))

        nowMillis += 16_000L
        service.verifyAttempt("bad")
        service.verifyAttempt("bad")
        assertEquals(BypassAttemptResult.LockedOut(30L), service.verifyAttempt("bad"))
    }
}
