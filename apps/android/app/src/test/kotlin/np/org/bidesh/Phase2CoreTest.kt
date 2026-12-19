package np.org.bidesh

import np.org.bidesh.domain.BikramSambatCalendar
import np.org.bidesh.domain.BsDate
import np.org.bidesh.domain.CurrencyEngine
import np.org.bidesh.domain.Ed25519Verifier
import np.org.bidesh.domain.PassportValidityStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class Phase2CoreTest {
    @Test
    fun bsAdRoundTripAccuracy() {
        val anchorAd = LocalDate.of(2013, 4, 14)
        val anchorBs = BikramSambatCalendar.adToBs(anchorAd)
        assertEquals(BsDate(2070, 1, 1), anchorBs)
        assertEquals(anchorAd, BikramSambatCalendar.bsToAd(BsDate(2070, 1, 1)))

        val testAd = LocalDate.of(2026, 12, 20)
        val testBs = BikramSambatCalendar.adToBs(testAd)!!
        assertEquals(testAd, BikramSambatCalendar.bsToAd(testBs))
    }

    @Test
    fun passportValidityGuardianRules() {
        val ref = LocalDate.of(2026, 12, 20)
        assertEquals(PassportValidityStatus.EXPIRED, BikramSambatCalendar.evaluatePassportValidity(ref.minusDays(1), ref))
        assertEquals(PassportValidityStatus.REJECT_RISK_UNDER_6_MONTHS, BikramSambatCalendar.evaluatePassportValidity(ref.plusDays(100), ref))
        assertEquals(PassportValidityStatus.RENEW_SOON_6_TO_9_MONTHS, BikramSambatCalendar.evaluatePassportValidity(ref.plusDays(220), ref))
        assertEquals(PassportValidityStatus.VALID_OVER_9_MONTHS, BikramSambatCalendar.evaluatePassportValidity(ref.plusDays(365), ref))
    }

    @Test
    fun nepaliCurrencyFormattingAndOverchargeAudit() {
        assertEquals("रु. १,२५,०००", CurrencyEngine.formatNpr(12500000L, devanagariDigits = true))
        assertEquals("Rs. 1,25,000", CurrencyEngine.formatNpr(12500000L, devanagariDigits = false))
        assertEquals(1360000L, CurrencyEngine.convertToNprPaisa(10000L, "USD"))

        val audit = CurrencyEngine.auditAgentDemand(officialNprMinor = 150000L, agentDemandedNprMinor = 25000000L)
        assertTrue(audit.isOvercharging)
        assertEquals(24850000L, audit.excessNprMinor)
    }

    @Test
    fun ed25519TamperRejected() {
        val badManifest = """{"manifest":{"pack_version":"1.0.0"},"signature_b64":"AAAA"}"""
        assertFalse(Ed25519Verifier.verifyManifestSignature(badManifest, "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="))
    }
}
