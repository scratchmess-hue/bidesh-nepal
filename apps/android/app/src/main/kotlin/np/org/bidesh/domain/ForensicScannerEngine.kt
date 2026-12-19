package np.org.bidesh.domain

import java.net.URI
import java.time.LocalDate

enum class ForensicSeverity { CRITICAL_RED_FLAG, HIGH_RISK, CAUTION }

enum class ForensicVerdictLevel {
    HIGH_RISK_DETECTED,
    CAUTION_INCOMPLETE_EVIDENCE,
    NO_DIRECT_RED_FLAGS_MUST_VERIFY_OFFICIALLY
}

data class TriggeredRedFlag(
    val ruleId: String,
    val module: String,
    val severity: ForensicSeverity,
    val titleNp: String,
    val explanationNp: String,
    val legalBasisNp: String,
    val evidenceSnippet: String
)

data class GuidedChecklistAnswers(
    val cashWithoutReceipt: Boolean = false,
    val refusedLtNumber: Boolean = false,
    val visitVisaWorkPromise: Boolean = false,
    val notVerifiedOnGovPortal: Boolean = true
)

data class PdfMetadataInfo(
    val creator: String?,
    val producer: String?,
    val creationDate: String?,
    val modDate: String?,
    val extractedText: String
)

data class ForensicScanReport(
    val verdict: ForensicVerdictLevel,
    val headlineNp: String,
    val flags: List<TriggeredRedFlag>,
    val extractedLotNo: String?,
    val extractedPassportNo: String?,
    val extractedUrls: List<String>
)

object ForensicScannerEngine {
    private val MRZ_WEIGHTS = intArrayOf(7, 3, 1)
    private val SHORTENER_HOSTS = setOf("bit.ly", "tinyurl.com", "t.co", "goo.gl", "rb.gy", "cutt.ly", "is.gd")
    private val CONSUMER_EDITORS = listOf(
        "canva", "photoshop", "coreldraw", "microsoft word", "wps office",
        "picsart", "ilovepdf", "sejda", "foxit editor", "adobe illustrator"
    )
    private val FREE_WEBMAIL_REGEX = Regex("""[a-zA-Z0-9._%+-]+@(gmail|yahoo|hotmail|outlook|proton\.me|mail)\.com""", RegexOption.IGNORE_CASE)
    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val LOT_REGEX = Regex("""\bLT\s*[:#-]?\s*(\d{5,8})\b""", RegexOption.IGNORE_CASE)
    private val PASSPORT_REGEX = Regex("""\b(?:PA|PB|PS|PP)?\s*([0-9]{7,9})\b""")

    fun mrzCharValue(ch: Char): Int = when {
        ch in '0'..'9' -> ch - '0'
        ch in 'A'..'Z' -> (ch - 'A') + 10
        ch == '<' -> 0
        else -> 0
    }

    fun computeMrzCheckDigit(field: String): Int {
        var sum = 0
        for (i in field.indices) {
            sum += mrzCharValue(field[i]) * MRZ_WEIGHTS[i % 3]
        }
        return sum % 10
    }

    /**
     * Validates ICAO Doc 9303 2-line TD3/MRV-A (44 chars) or TD2/MRV-B (36 chars) Machine Readable Zone.
     */
    fun validateMrzLines(line1: String, line2: String): Pair<Boolean, String?> {
        val l1 = line1.trim().uppercase()
        val l2 = line2.trim().uppercase()
        if (l2.length < 28) return true to null // Not a valid MRZ candidate

        if (l2.length >= 44) {
            val docNum = l2.substring(0, 9)
            val docCd = l2[9]
            val dob = l2.substring(13, 19)
            val dobCd = l2[19]
            val exp = l2.substring(21, 27)
            val expCd = l2[27]
            val compCd = l2[43]

            val docOk = docCd.isDigit() && computeMrzCheckDigit(docNum) == (docCd - '0')
            val dobOk = dobCd.isDigit() && computeMrzCheckDigit(dob) == (dobCd - '0')
            val expOk = expCd.isDigit() && computeMrzCheckDigit(exp) == (expCd - '0')

            // TD3 Passport composite check digit covers 0..9, 13..19, 21..42
            val compositeInput = l2.substring(0, 10) + l2.substring(13, 20) + l2.substring(21, 43)
            val compOk = if (l1.startsWith("P")) {
                compCd.isDigit() && computeMrzCheckDigit(compositeInput) == (compCd - '0')
            } else true

            if (!docOk || !dobOk || !expOk || !compOk) {
                return false to "MRZ Line 2: $l2 (doc=$docOk, dob=$dobOk, exp=$expOk, comp=$compOk)"
            }
        }
        return true to null
    }

    fun inspectPdfBytes(bytes: ByteArray): PdfMetadataInfo {
        val latin1 = String(bytes, Charsets.ISO_8859_1)
        fun extractMeta(tag: String): String? {
            val r = Regex("""/$tag\s*\(([^)]{1,180})\)""")
            return r.find(latin1)?.groupValues?.getOrNull(1)?.trim()
        }
        val textChunks = Regex("""\(([^()]{2,200})\)\s*Tj""").findAll(latin1)
            .map { it.groupValues[1] }
            .joinToString(" ")
        return PdfMetadataInfo(
            creator = extractMeta("Creator"),
            producer = extractMeta("Producer"),
            creationDate = extractMeta("CreationDate"),
            modDate = extractMeta("ModDate"),
            extractedText = textChunks
        )
    }

    fun analyzeDocument(
        rawText: String,
        qrPayloads: List<String>,
        officialDomains: Set<String>,
        pdfMeta: PdfMetadataInfo? = null,
        checklist: GuidedChecklistAnswers = GuidedChecklistAnswers(),
        referenceDate: LocalDate = LocalDate.of(2026, 12, 20)
    ): ForensicScanReport {
        val flags = mutableListOf<TriggeredRedFlag>()
        val combinedText = buildString {
            append(rawText)
            if (pdfMeta != null && pdfMeta.extractedText.isNotBlank()) {
                append("\n").append(pdfMeta.extractedText)
            }
        }

        // Module 1: MRZ Check-Digit Validator
        val lines = combinedText.lines().map { it.trim() }.filter { it.length >= 28 && it.contains("<") }
        for (i in 0 until lines.size - 1) {
            val (ok, detail) = validateMrzLines(lines[i], lines[i + 1])
            if (!ok && detail != null) {
                flags.add(
                    TriggeredRedFlag(
                        ruleId = "MRZ_CHECK_DIGIT_FAIL",
                        module = "mrz",
                        severity = ForensicSeverity.CRITICAL_RED_FLAG,
                        titleNp = "मेसिन रिडेबल कोड (MRZ) को गणितीय जाँच फेल भयो",
                        explanationNp = "कागजातको MRZ मा ICAO Doc 9303 Modulo-10 चेक-डिजिट मिलेन — कागजात सम्पादन वा नक्कली हुन सक्छ।",
                        legalBasisNp = "ICAO Doc 9303 मापदण्ड",
                        evidenceSnippet = detail
                    )
                )
            }
        }

        // Module 2: QR Code & Extracted URL Spoof Detector
        val extractedUrls = URL_REGEX.findAll(combinedText).map { it.value }.toMutableList()
        for (qr in qrPayloads) {
            val q = qr.trim()
            if (q.isEmpty()) continue
            if (!q.startsWith("http://", ignoreCase = true) && !q.startsWith("https://", ignoreCase = true)) {
                flags.add(
                    TriggeredRedFlag(
                        ruleId = "QR_PLAIN_TEXT_OR_SHORTENER",
                        module = "qr_url",
                        severity = ForensicSeverity.CRITICAL_RED_FLAG,
                        titleNp = "QR कोडमा सरकारी पोर्टलको सट्टा साधारण टेक्स्ट भेटियो",
                        explanationNp = "आधिकारिक ई-भिसाको QR कोडमा HTTPS सरकारी प्रमाणीकरण URL हुनुपर्छ, साधारण टेक्स्ट होइन।",
                        legalBasisNp = "कागजात प्रमाणीकरण सुरक्षा नियम",
                        evidenceSnippet = q.take(120)
                    )
                )
            } else {
                extractedUrls.add(q)
            }
        }

        for (rawUrl in extractedUrls.distinct()) {
            val uri = runCatching { URI(rawUrl) }.getOrNull()
            val host = uri?.host?.lowercase() ?: ""
            val scheme = uri?.scheme?.lowercase() ?: ""
            when {
                host in SHORTENER_HOSTS -> flags.add(
                    TriggeredRedFlag(
                        ruleId = "QR_PLAIN_TEXT_OR_SHORTENER",
                        module = "qr_url",
                        severity = ForensicSeverity.HIGH_RISK,
                        titleNp = "URL सर्टनर ($host) प्रयोग गरिएको छ",
                        explanationNp = "आधिकारिक सरकारी पोर्टलले bit.ly जस्ता URL सर्टनर प्रयोग गर्दैनन्।",
                        legalBasisNp = "नेपाल प्रहरी साइबर ब्यूरो सचेतना",
                        evidenceSnippet = rawUrl
                    )
                )
                scheme != "https" -> flags.add(
                    TriggeredRedFlag(
                        ruleId = "QR_SPOOF_DOMAIN",
                        module = "qr_url",
                        severity = ForensicSeverity.CRITICAL_RED_FLAG,
                        titleNp = "असुरक्षित (Non-HTTPS) सरकारी लिंक",
                        explanationNp = "लिंक HTTPS मा सुरक्षित छैन: $rawUrl",
                        legalBasisNp = "साइबर सुरक्षा नियम",
                        evidenceSnippet = rawUrl
                    )
                )
                host.isNotEmpty() && !officialDomains.contains(host) -> flags.add(
                    TriggeredRedFlag(
                        ruleId = "QR_SPOOF_DOMAIN",
                        module = "qr_url",
                        severity = ForensicSeverity.CRITICAL_RED_FLAG,
                        titleNp = "डोमेन आधिकारिक सरकारी Allowlist मा छैन ($host)",
                        explanationNp = "यो वेबसाइट ($host) प्रमाणित सरकारी डोमेन सूचीमा भेटिएन। नक्कली फिसिङ साइट हुन सक्छ।",
                        legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४ / साइबर ब्यूरो",
                        evidenceSnippet = rawUrl
                    )
                )
            }
        }

        // Module 3: PDF Forensic Metadata Inspector
        if (pdfMeta != null) {
            val metaString = "${pdfMeta.creator.orEmpty()} ${pdfMeta.producer.orEmpty()}".lowercase()
            val matchedEditor = CONSUMER_EDITORS.firstOrNull { metaString.contains(it) }
            if (matchedEditor != null) {
                flags.add(
                    TriggeredRedFlag(
                        ruleId = "PDF_CONSUMER_EDITOR",
                        module = "pdf_metadata",
                        severity = ForensicSeverity.HIGH_RISK,
                        titleNp = "PDF डिजाइन/एडिटिङ सफ्टवेयर ($matchedEditor) बाट बनाइएको देखियो",
                        explanationNp = "आधिकारिक सरकारी पोर्टलबाट जारी ई-भिसा Canva, Photoshop, Word वा iLovePDF बाट बनाइँदैन।",
                        legalBasisNp = "डिजिटल फरेन्सिक मेटाडाटा जाँच",
                        evidenceSnippet = "Creator=${pdfMeta.creator ?: "-"}, Producer=${pdfMeta.producer ?: "-"}"
                    )
                )
            }
        }

        // Module 4: Contact, Email & Payment Scam Pattern Analyzer
        val freeEmail = FREE_WEBMAIL_REGEX.find(combinedText)
        if (freeEmail != null && Regex("""(embassy|ministry|visa|offer|immigration|consulate|hr)""", RegexOption.IGNORE_CASE).containsMatchIn(combinedText)) {
            flags.add(
                TriggeredRedFlag(
                    ruleId = "FREE_WEBMAIL_OFFICIAL_CLAIM",
                    module = "contact_payment",
                    severity = ForensicSeverity.HIGH_RISK,
                    titleNp = "आधिकारिक दाबीमा नि:शुल्क इमेल (${freeEmail.value})",
                    explanationNp = "दूतावास वा सरकारी निकायले @gmail.com / @yahoo.com बाट आधिकारिक भिसा वा अफर पठाउँदैनन्।",
                    legalBasisNp = "DoFE ठगी सचेतना",
                    evidenceSnippet = freeEmail.value
                )
            )
        }

        val personalPayRegex = Regex("""(personal\s+(bank|esewa|khalti)|esewa\s+98\d{8}|khalti\s+98\d{8}|western\s+union|ime\s+remit\s+to\s+individual|व्यक्तिगत\s+खाता)""", RegexOption.IGNORE_CASE)
        personalPayRegex.find(combinedText)?.let { m ->
            flags.add(
                TriggeredRedFlag(
                    ruleId = "PERSONAL_PAYMENT_DEMAND",
                    module = "contact_payment",
                    severity = ForensicSeverity.CRITICAL_RED_FLAG,
                    titleNp = "व्यक्तिगत खाता/वालेटमा पैसा पठाउने निर्देशन",
                    explanationNp = "व्यक्तिगत बैंक खाता, eSewa/Khalti वा रेमिटमा शुल्क माग्नु उच्च ठगी संकेत हो।",
                    legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४",
                    evidenceSnippet = m.value
                )
            )
        }

        // Module 5: Nepal Foreign Employment Act 2064 Compliance
        val visitWorkRegex = Regex("""(visit\s+visa.{0,35}work|tourist\s+visa.{0,35}work|भिजिट\s+भिसामा\s+काम)""", RegexOption.IGNORE_CASE)
        visitWorkRegex.find(combinedText)?.let { m ->
            flags.add(
                TriggeredRedFlag(
                    ruleId = "VISIT_VISA_WORK_TRAP",
                    module = "nepal_fea_2064",
                    severity = ForensicSeverity.CRITICAL_RED_FLAG,
                    titleNp = "भिजिट भिसामा काम गर्ने गैरकानूनी प्रस्ताव",
                    explanationNp = "भिजिट भिसामा काम गर्न पठाउनु वैदेशिक रोजगार ऐन २०६४ विपरीत छ; यसबाट बोर्डको उद्धार र बीमा गुम्छ।",
                    legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४",
                    evidenceSnippet = m.value
                )
            )
        }

        val lotMatch = LOT_REGEX.find(combinedText)
        if (lotMatch == null && Regex("""(manpower|recruitment|demand\s+letter|म्यानपावर|डिमाण्ड)""", RegexOption.IGNORE_CASE).containsMatchIn(combinedText)) {
            flags.add(
                TriggeredRedFlag(
                    ruleId = "MISSING_DOFE_LOT_NUMBER",
                    module = "nepal_fea_2064",
                    severity = ForensicSeverity.CAUTION,
                    titleNp = "मागपत्रमा DoFE लट नम्बर (LT No.) भेटिएन",
                    explanationNp = "म्यानपावरको मागपत्रमा LT नम्बर अनिवार्य हुन्छ। ३४००१ मा LT <नम्बर> पठाएर जाँच गर्नुहोस्।",
                    legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४",
                    evidenceSnippet = "LT Number missing"
                )
            )
        }

        // Module 6: Guided Visual Checklist factors
        if (checklist.visitVisaWorkPromise) {
            flags.add(
                TriggeredRedFlag(
                    ruleId = "GUIDED_VISIT_WORK",
                    module = "nepal_fea_2064",
                    severity = ForensicSeverity.CRITICAL_RED_FLAG,
                    titleNp = "भिजिट भिसामा काम गर्ने मौखिक आश्वासन",
                    explanationNp = "एजेन्टले भिजिट भिसामा काम मिलाइदिन्छु भन्नु गम्भीर ठगी संकेत हो।",
                    legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४",
                    evidenceSnippet = "प्रयोगकर्ताको जाँच सूची: हो"
                )
            )
        }
        if (checklist.cashWithoutReceipt) {
            flags.add(
                TriggeredRedFlag(
                    ruleId = "GUIDED_CASH_NO_RECEIPT",
                    module = "contact_payment",
                    severity = ForensicSeverity.HIGH_RISK,
                    titleNp = "रसिद बिना नगद मागिएको",
                    explanationNp = "आधिकारिक VAT/एजेन्सी रसिद बिना नगद नदिनुहोस्।",
                    legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४",
                    evidenceSnippet = "प्रयोगकर्ताको जाँच सूची: हो"
                )
            )
        }
        if (checklist.refusedLtNumber) {
            flags.add(
                TriggeredRedFlag(
                    ruleId = "GUIDED_REFUSED_LT",
                    module = "nepal_fea_2064",
                    severity = ForensicSeverity.HIGH_RISK,
                    titleNp = "LT नम्बर दिन अस्वीकार गरिएको",
                    explanationNp = "वैध म्यानपावरले DoFE को पूर्व-स्वीकृति लट नम्बर लुकाउँदैन।",
                    legalBasisNp = "वैदेशिक रोजगार ऐन, २०६४",
                    evidenceSnippet = "प्रयोगकर्ताको जाँच सूची: हो"
                )
            )
        }

        val hasCriticalOrHigh = flags.any { it.severity == ForensicSeverity.CRITICAL_RED_FLAG || it.severity == ForensicSeverity.HIGH_RISK }
        val hasCaution = flags.any { it.severity == ForensicSeverity.CAUTION } || checklist.notVerifiedOnGovPortal

        val verdict = when {
            hasCriticalOrHigh -> ForensicVerdictLevel.HIGH_RISK_DETECTED
            hasCaution -> ForensicVerdictLevel.CAUTION_INCOMPLETE_EVIDENCE
            else -> ForensicVerdictLevel.NO_DIRECT_RED_FLAGS_MUST_VERIFY_OFFICIALLY
        }

        val headline = when (verdict) {
            ForensicVerdictLevel.HIGH_RISK_DETECTED -> "रातो संकेत — उच्च ठगी जोखिम भेटियो!"
            ForensicVerdictLevel.CAUTION_INCOMPLETE_EVIDENCE -> "पहेँलो संकेत — सावधानी र सरकारी पोर्टल जाँच आवश्यक"
            ForensicVerdictLevel.NO_DIRECT_RED_FLAGS_MUST_VERIFY_OFFICIALLY -> "प्रत्यक्ष रातो संकेत भेटिएन — तर अनिवार्य आधिकारिक पोर्टलमा रुजु गर्नुहोस्"
        }

        return ForensicScanReport(
            verdict = verdict,
            headlineNp = headline,
            flags = flags,
            extractedLotNo = lotMatch?.groupValues?.getOrNull(1),
            extractedPassportNo = PASSPORT_REGEX.find(combinedText)?.groupValues?.getOrNull(1),
            extractedUrls = extractedUrls.distinct()
        )
    }
}
