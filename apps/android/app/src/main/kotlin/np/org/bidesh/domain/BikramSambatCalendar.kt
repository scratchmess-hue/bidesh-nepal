package np.org.bidesh.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class BsDate(val year: Int, val month: Int, val day: Int) {
    fun formatNp(devanagariDigits: Boolean = true): String {
        val y = year.toString()
        val m = month.toString().padStart(2, '0')
        val d = day.toString().padStart(2, '0')
        val raw = "$y-$m-$d"
        return if (devanagariDigits) CurrencyEngine.toDevanagariDigits(raw) else raw
    }

    fun monthNameNp(): String = MONTH_NAMES_NP.getOrElse(month - 1) { "" }

    companion object {
        val MONTH_NAMES_NP = listOf(
            "बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज",
            "कार्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"
        )
    }
}

enum class PassportValidityStatus {
    VALID_OVER_9_MONTHS,
    RENEW_SOON_6_TO_9_MONTHS,
    REJECT_RISK_UNDER_6_MONTHS,
    EXPIRED
}

object BikramSambatCalendar {
    val KATHMANDU_ZONE: ZoneId = ZoneId.of("Asia/Kathmandu") // UTC+05:45

    // Reference anchor: 2070-01-01 BS == 2013-04-14 AD
    private val ANCHOR_AD = LocalDate.of(2013, 4, 14)
    private const val ANCHOR_BS_YEAR = 2070

    // Verified BS month day counts for 2070..2090 BS
    private val BS_MONTH_DAYS: Map<Int, IntArray> = mapOf(
        2070 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2071 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2072 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2073 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2074 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2075 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2076 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2077 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2078 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2079 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2080 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2081 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2082 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2084 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2085 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2086 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2087 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2088 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2089 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2090 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30)
    )

    fun todayKathmanduAd(): LocalDate = LocalDate.now(KATHMANDU_ZONE)

    fun adToBs(ad: LocalDate): BsDate? {
        var days = ChronoUnit.DAYS.between(ANCHOR_AD, ad).toInt()
        if (days < 0) return null
        var year = ANCHOR_BS_YEAR
        while (year <= 2090) {
            val months = BS_MONTH_DAYS[year] ?: return null
            val yearDays = months.sum()
            if (days < yearDays) {
                var m = 0
                while (m < 12) {
                    if (days < months[m]) {
                        return BsDate(year, m + 1, days + 1)
                    }
                    days -= months[m]
                    m++
                }
            }
            days -= yearDays
            year++
        }
        return null
    }

    fun bsToAd(bs: BsDate): LocalDate? {
        if (bs.year < ANCHOR_BS_YEAR || bs.year > 2090 || bs.month !in 1..12) return null
        val targetMonths = BS_MONTH_DAYS[bs.year] ?: return null
        if (bs.day < 1 || bs.day > targetMonths[bs.month - 1]) return null

        var totalDays = 0L
        for (y in ANCHOR_BS_YEAR until bs.year) {
            totalDays += (BS_MONTH_DAYS[y] ?: return null).sum()
        }
        for (m in 0 until (bs.month - 1)) {
            totalDays += targetMonths[m]
        }
        totalDays += (bs.day - 1)
        return ANCHOR_AD.plusDays(totalDays)
    }

    fun evaluatePassportValidity(expiryAd: LocalDate, referenceAd: LocalDate = todayKathmanduAd()): PassportValidityStatus {
        val daysLeft = ChronoUnit.DAYS.between(referenceAd, expiryAd)
        return when {
            daysLeft <= 0 -> PassportValidityStatus.EXPIRED
            daysLeft < 183 -> PassportValidityStatus.REJECT_RISK_UNDER_6_MONTHS
            daysLeft < 274 -> PassportValidityStatus.RENEW_SOON_6_TO_9_MONTHS
            else -> PassportValidityStatus.VALID_OVER_9_MONTHS
        }
    }
}
