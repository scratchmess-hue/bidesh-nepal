package np.org.bidesh.domain

data class ExchangeRateEntry(
    val currencyCode: String,
    val unit: Int,
    val nprPerUnitMinor: Long, // NPR paisa per 1 unit (scaled x100)
    val rateDate: String,
    val sourceAuthority: String
)

data class OverchargeAuditResult(
    val officialNprMinor: Long,
    val agentDemandedNprMinor: Long,
    val excessNprMinor: Long,
    val isOvercharging: Boolean,
    val summaryNp: String
)

object CurrencyEngine {
    private val DEVANAGARI_DIGITS = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

    // Offline NRB reference snapshot (rates can be manually overridden offline or refreshed online)
    val DEFAULT_OFFLINE_RATES: Map<String, ExchangeRateEntry> = mapOf(
        "NPR" to ExchangeRateEntry("NPR", 1, 100L, "2026-12-20", "Nepal Rastra Bank (Base)"),
        "USD" to ExchangeRateEntry("USD", 1, 13600L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "AED" to ExchangeRateEntry("AED", 1, 3703L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "QAR" to ExchangeRateEntry("QAR", 1, 3735L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "SAR" to ExchangeRateEntry("SAR", 1, 3626L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "MYR" to ExchangeRateEntry("MYR", 1, 3050L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "AUD" to ExchangeRateEntry("AUD", 1, 8650L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "GBP" to ExchangeRateEntry("GBP", 1, 17150L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "CAD" to ExchangeRateEntry("CAD", 1, 9550L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "EUR" to ExchangeRateEntry("EUR", 1, 14250L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "JPY" to ExchangeRateEntry("JPY", 10, 880L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)"),
        "KRW" to ExchangeRateEntry("KRW", 100, 945L, "2026-12-20", "NRB Reference Snapshot (Manual Override Supported)")
    )

    fun toDevanagariDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(DEVANAGARI_DIGITS[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Format integer paisa in Nepali/South Asian digit grouping (e.g., 12500000 paisa -> रु. १,२५,०००).
     */
    fun formatNpr(paisa: Long, devanagariDigits: Boolean = true): String {
        val negative = paisa < 0
        val absPaisa = if (negative) -paisa else paisa
        val rupees = absPaisa / 100L
        val remPaisa = absPaisa % 100L

        val grouped = formatSouthAsianGrouping(rupees)
        val body = if (remPaisa == 0L) grouped else "$grouped.${remPaisa.toString().padStart(2, '0')}"
        val prefix = if (negative) "-रु. " else "रु. "
        val full = if (devanagariDigits) prefix + toDevanagariDigits(body) else (if (negative) "-Rs. $body" else "Rs. $body")
        return full
    }

    fun formatSouthAsianGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        var rest = s.dropLast(3)
        val parts = mutableListOf<String>()
        while (rest.length > 2) {
            parts.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) parts.add(0, rest)
        return parts.joinToString(",") + "," + last3
    }

    /**
     * Convert foreign minor units (e.g., USD cents) to NPR paisa using integer arithmetic.
     */
    fun convertToNprPaisa(foreignMinor: Long, currencyCode: String, customRateNprPerUnitMinor: Long? = null): Long {
        if (currencyCode == "NPR") return foreignMinor
        val entry = DEFAULT_OFFLINE_RATES[currencyCode]
        val rateNprMinor = customRateNprPerUnitMinor ?: entry?.nprPerUnitMinor ?: 10000L
        return (foreignMinor * rateNprMinor) / 100L
    }

    fun auditAgentDemand(officialNprMinor: Long, agentDemandedNprMinor: Long, devanagariDigits: Boolean = true): OverchargeAuditResult {
        val excess = (agentDemandedNprMinor - officialNprMinor).coerceAtLeast(0L)
        val isOver = agentDemandedNprMinor > officialNprMinor
        val summary = if (isOver) {
            "चेतावनी: एजेन्टले आधिकारिक/तोकिएको लागतभन्दा ${formatNpr(excess, devanagariDigits)} बढी माग गरेको देखिन्छ! रसिद बिना नगद नदिनुहोस्।"
        } else {
            "मागिएको रकम तोकिएको आधिकारिक लागत सीमाभित्र देखिन्छ। तैपनि बैंक भुक्तानी र आधिकारिक VAT रसिद अनिवार्य लिनुहोस्।"
        }
        return OverchargeAuditResult(
            officialNprMinor = officialNprMinor,
            agentDemandedNprMinor = agentDemandedNprMinor,
            excessNprMinor = excess,
            isOvercharging = isOver,
            summaryNp = summary
        )
    }
}
