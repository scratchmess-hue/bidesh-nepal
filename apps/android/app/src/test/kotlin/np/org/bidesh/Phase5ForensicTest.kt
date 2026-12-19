package np.org.bidesh

import np.org.bidesh.domain.ForensicScannerEngine
import np.org.bidesh.domain.ForensicVerdictLevel
import np.org.bidesh.domain.PdfMetadataInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Phase5ForensicTest {
    private val allowlist = setOf("smartservices.icp.gov.ae", "portal.moi.gov.qa", "feims.dofe.gov.np")

    @Test
    fun mrzIcaoDoc9303Validation() {
        val l1 = "P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<"
        val validL2 = "L898902C36UTO7408122F1204159ZE184226B<<<<<10"
        val tamperedL2 = "L898902C36UTO7408132F1204159ZE184226B<<<<<10"
        assertTrue(ForensicScannerEngine.validateMrzLines(l1, validL2).first)
        assertFalse(ForensicScannerEngine.validateMrzLines(l1, tamperedL2).first)
    }

    @Test
    fun qrSpoofAndShortenerDetection() {
        val spoofReport = ForensicScannerEngine.analyzeDocument(
            rawText = "",
            qrPayloads = listOf("https://icp-uae-check.com/verify?id=123"),
            officialDomains = allowlist
        )
        assertEquals(ForensicVerdictLevel.HIGH_RISK_DETECTED, spoofReport.verdict)
        assertTrue(spoofReport.flags.any { it.ruleId == "QR_SPOOF_DOMAIN" })

        val legitimateReport = ForensicScannerEngine.analyzeDocument(
            rawText = "",
            qrPayloads = listOf("https://smartservices.icp.gov.ae/verify"),
            officialDomains = allowlist
        )
        assertFalse(legitimateReport.flags.any { it.ruleId == "QR_SPOOF_DOMAIN" })
    }

    @Test
    fun pdfConsumerEditorAndFea2064Detection() {
        val pdfBytes = "%PDF-1.4\n1 0 obj\n<< /Creator (Canva) /Producer (Canva PDF) >>\nendobj".toByteArray(Charsets.ISO_8859_1)
        val meta = ForensicScannerEngine.inspectPdfBytes(pdfBytes)
        assertEquals("Canva", meta.creator)

        val report = ForensicScannerEngine.analyzeDocument(
            rawText = "Visit visa ma gayera work visa change garne. Send fee to personal eSewa 9800000000. Contact embassy.uae@gmail.com",
            qrPayloads = emptyList(),
            officialDomains = allowlist,
            pdfMeta = meta
        )
        assertEquals(ForensicVerdictLevel.HIGH_RISK_DETECTED, report.verdict)
        assertTrue(report.flags.any { it.ruleId == "PDF_CONSUMER_EDITOR" })
        assertTrue(report.flags.any { it.ruleId == "VISIT_VISA_WORK_TRAP" })
        assertTrue(report.flags.any { it.ruleId == "PERSONAL_PAYMENT_DEMAND" })
        assertTrue(report.flags.any { it.ruleId == "FREE_WEBMAIL_OFFICIAL_CLAIM" })
    }
}
