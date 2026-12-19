package np.org.bidesh.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import np.org.bidesh.domain.Ed25519Verifier
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CountryInfo(
    val iso2: String,
    val iso3: String,
    val nameEn: String,
    val nameNp: String,
    val continentNp: String,
    val continentEn: String,
    val lat: Double,
    val lon: Double,
    val currencyCode: String,
    val isTopCorridor: Boolean,
    val passportEntryType: String,
    val responsibleMissionId: String,
    val officialVisaPortalUrl: String?,
    val statusCheckUrl: String?,
    val sourceAuthority: String,
    val sourceUrl: String,
    val lastVerifiedAt: String,
    val verificationStatus: String
)

data class EmbassyInfo(
    val missionId: String,
    val missionType: String,
    val nameNp: String,
    val nameEn: String,
    val hostCountryIso2: String,
    val cityEn: String,
    val cityNp: String,
    val officialPortalUrl: String?,
    val emergencyPhone: String?,
    val sourceAuthority: String,
    val sourceUrl: String,
    val lastVerifiedAt: String
)

data class VisaPathwayInfo(
    val pathwayId: String,
    val countryIso2: String,
    val visaCategory: String,
    val titleNp: String,
    val titleEn: String,
    val officialPortalUrl: String?,
    val statusCheckUrl: String?,
    val nepalStepsNp: List<String>,
    val foreignStepsNp: List<String>,
    val documentsNp: List<String>,
    val scamAlertsNp: List<String>,
    val sourceAuthority: String,
    val sourceUrl: String,
    val lastVerifiedAt: String,
    val verificationStatus: String
)

data class LegalFeeInfo(
    val feeId: String,
    val countryIso2: String,
    val pathwayType: String,
    val labelNp: String,
    val labelEn: String,
    val currencyCode: String,
    val amountMinor: Long?,
    val isEstimate: Boolean,
    val notesNp: String,
    val sourceAuthority: String,
    val sourceUrl: String,
    val lastVerifiedAt: String,
    val verificationStatus: String
)

data class NepalAuthorityInfo(
    val authorityId: String,
    val nameNp: String,
    val nameEn: String,
    val primaryUrl: String,
    val secondaryUrl: String?,
    val smsShortcode: String?,
    val smsFormatNp: String?,
    val hotline: String?,
    val governingLawNp: String
)

data class PackVerificationState(
    val packVersion: String,
    val lastVerifiedAt: String,
    val sha256Short: String,
    val signatureVerified: Boolean,
    val countriesCount: Int
)

class PackRepository(private val context: Context) {
    private var contentDb: SQLiteDatabase? = null
    private var userDb: SQLiteDatabase? = null
    var verificationState: PackVerificationState = PackVerificationState("1.0.0", "2026-12-20", "", false, 0)
        private set

    fun initialize() {
        val packsDir = File(context.filesDir, "packs").apply { mkdirs() }
        val dbFile = File(packsDir, "bidesh_content_v1.db")

        val dbBytes = context.assets.open("packs/bidesh_content_v1.db").use { it.readBytes() }
        val manifestJson = context.assets.open("packs/bidesh_pack_manifest.json").use { it.bufferedReader().readText() }
        val pubB64 = context.assets.open("packs/ed25519_public.b64").use { it.bufferedReader().readText() }

        val manifestObj = JSONObject(manifestJson).getJSONObject("manifest")
        val expectedSha = manifestObj.getString("sha256")
        val actualSha = Ed25519Verifier.sha256Hex(dbBytes)
        val sigOk = (expectedSha == actualSha) && Ed25519Verifier.verifyManifestSignature(manifestJson, pubB64)

        if (!dbFile.exists() || dbFile.length() != dbBytes.size.toLong()) {
            dbFile.writeBytes(dbBytes)
        }

        contentDb = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        val count = contentDb?.rawQuery("SELECT COUNT(*) FROM countries", null)?.use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        } ?: 0

        verificationState = PackVerificationState(
            packVersion = manifestObj.optString("pack_version", "1.0.0"),
            lastVerifiedAt = manifestObj.optString("built_at", "2026-12-20").take(10),
            sha256Short = actualSha.take(12),
            signatureVerified = sigOk,
            countriesCount = count
        )

        val userDbFile = File(context.filesDir, "bidesh_user_state.db")
        userDb = SQLiteDatabase.openOrCreateDatabase(userDbFile, null).apply {
            execSQL(
                """
                CREATE TABLE IF NOT EXISTS user_checklists (
                    item_key TEXT PRIMARY KEY,
                    checked INTEGER NOT NULL
                )
                """.trimIndent()
            )
            execSQL(
                """
                CREATE TABLE IF NOT EXISTS user_settings (
                    key TEXT PRIMARY KEY,
                    value TEXT NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    fun getAllCountries(): List<CountryInfo> = queryCountries("SELECT * FROM countries ORDER BY is_top_corridor DESC, name_en ASC", emptyArray())

    fun searchCountries(query: String): List<CountryInfo> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return getAllCountries()
        val ftsTerm = trimmed.replace("\"", "") + "*"
        val ftsResults = try {
            queryCountries(
                """
                SELECT c.* FROM countries c
                JOIN countries_fts f ON c.iso2 = f.iso2
                WHERE countries_fts MATCH ?
                ORDER BY c.is_top_corridor DESC, c.name_en ASC
                """.trimIndent(),
                arrayOf(ftsTerm)
            )
        } catch (_: Exception) {
            emptyList()
        }
        if (ftsResults.isNotEmpty()) return ftsResults
        val like = "%$trimmed%"
        return queryCountries(
            "SELECT * FROM countries WHERE name_en LIKE ? OR name_np LIKE ? OR search_aliases LIKE ? ORDER BY is_top_corridor DESC, name_en ASC",
            arrayOf(like, like, like)
        )
    }

    private fun queryCountries(sql: String, args: Array<String>): List<CountryInfo> {
        val db = contentDb ?: return emptyList()
        val list = mutableListOf<CountryInfo>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    CountryInfo(
                        iso2 = c.getString(c.getColumnIndexOrThrow("iso2")),
                        iso3 = c.getString(c.getColumnIndexOrThrow("iso3")),
                        nameEn = c.getString(c.getColumnIndexOrThrow("name_en")),
                        nameNp = c.getString(c.getColumnIndexOrThrow("name_np")),
                        continentNp = c.getString(c.getColumnIndexOrThrow("continent_np")),
                        continentEn = c.getString(c.getColumnIndexOrThrow("continent_en")),
                        lat = c.getDouble(c.getColumnIndexOrThrow("lat")),
                        lon = c.getDouble(c.getColumnIndexOrThrow("lon")),
                        currencyCode = c.getString(c.getColumnIndexOrThrow("currency_code")),
                        isTopCorridor = c.getInt(c.getColumnIndexOrThrow("is_top_corridor")) == 1,
                        passportEntryType = c.getString(c.getColumnIndexOrThrow("passport_entry_type")),
                        responsibleMissionId = c.getString(c.getColumnIndexOrThrow("responsible_mission_id")),
                        officialVisaPortalUrl = c.getString(c.getColumnIndexOrThrow("official_visa_portal_url")),
                        statusCheckUrl = c.getString(c.getColumnIndexOrThrow("status_check_url")),
                        sourceAuthority = c.getString(c.getColumnIndexOrThrow("source_authority")),
                        sourceUrl = c.getString(c.getColumnIndexOrThrow("source_url")),
                        lastVerifiedAt = c.getString(c.getColumnIndexOrThrow("last_verified_at")),
                        verificationStatus = c.getString(c.getColumnIndexOrThrow("verification_status"))
                    )
                )
            }
        }
        return list
    }

    fun getMissionById(missionId: String): EmbassyInfo? {
        val db = contentDb ?: return null
        return db.rawQuery("SELECT * FROM embassies WHERE mission_id = ?", arrayOf(missionId)).use { c ->
            if (!c.moveToFirst()) null else EmbassyInfo(
                missionId = c.getString(c.getColumnIndexOrThrow("mission_id")),
                missionType = c.getString(c.getColumnIndexOrThrow("mission_type")),
                nameNp = c.getString(c.getColumnIndexOrThrow("name_np")),
                nameEn = c.getString(c.getColumnIndexOrThrow("name_en")),
                hostCountryIso2 = c.getString(c.getColumnIndexOrThrow("host_country_iso2")),
                cityEn = c.getString(c.getColumnIndexOrThrow("city_en")),
                cityNp = c.getString(c.getColumnIndexOrThrow("city_np")),
                officialPortalUrl = c.getString(c.getColumnIndexOrThrow("official_portal_url")),
                emergencyPhone = c.getString(c.getColumnIndexOrThrow("emergency_phone")),
                sourceAuthority = c.getString(c.getColumnIndexOrThrow("source_authority")),
                sourceUrl = c.getString(c.getColumnIndexOrThrow("source_url")),
                lastVerifiedAt = c.getString(c.getColumnIndexOrThrow("last_verified_at"))
            )
        }
    }

    fun getAllMissions(): List<EmbassyInfo> {
        val db = contentDb ?: return emptyList()
        val list = mutableListOf<EmbassyInfo>()
        db.rawQuery("SELECT * FROM embassies ORDER BY mission_id ASC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    EmbassyInfo(
                        missionId = c.getString(c.getColumnIndexOrThrow("mission_id")),
                        missionType = c.getString(c.getColumnIndexOrThrow("mission_type")),
                        nameNp = c.getString(c.getColumnIndexOrThrow("name_np")),
                        nameEn = c.getString(c.getColumnIndexOrThrow("name_en")),
                        hostCountryIso2 = c.getString(c.getColumnIndexOrThrow("host_country_iso2")),
                        cityEn = c.getString(c.getColumnIndexOrThrow("city_en")),
                        cityNp = c.getString(c.getColumnIndexOrThrow("city_np")),
                        officialPortalUrl = c.getString(c.getColumnIndexOrThrow("official_portal_url")),
                        emergencyPhone = c.getString(c.getColumnIndexOrThrow("emergency_phone")),
                        sourceAuthority = c.getString(c.getColumnIndexOrThrow("source_authority")),
                        sourceUrl = c.getString(c.getColumnIndexOrThrow("source_url")),
                        lastVerifiedAt = c.getString(c.getColumnIndexOrThrow("last_verified_at"))
                    )
                )
            }
        }
        return list
    }

    fun getPathwaysForCountry(iso2: String): List<VisaPathwayInfo> {
        val db = contentDb ?: return emptyList()
        val list = mutableListOf<VisaPathwayInfo>()
        db.rawQuery("SELECT * FROM visa_pathways WHERE country_iso2 = ?", arrayOf(iso2)).use { c ->
            while (c.moveToNext()) {
                list.add(
                    VisaPathwayInfo(
                        pathwayId = c.getString(c.getColumnIndexOrThrow("pathway_id")),
                        countryIso2 = c.getString(c.getColumnIndexOrThrow("country_iso2")),
                        visaCategory = c.getString(c.getColumnIndexOrThrow("visa_category")),
                        titleNp = c.getString(c.getColumnIndexOrThrow("title_np")),
                        titleEn = c.getString(c.getColumnIndexOrThrow("title_en")),
                        officialPortalUrl = c.getString(c.getColumnIndexOrThrow("official_portal_url")),
                        statusCheckUrl = c.getString(c.getColumnIndexOrThrow("status_check_url")),
                        nepalStepsNp = parseJsonStringArray(c.getString(c.getColumnIndexOrThrow("nepal_steps_json"))),
                        foreignStepsNp = parseJsonStringArray(c.getString(c.getColumnIndexOrThrow("foreign_steps_json"))),
                        documentsNp = parseJsonStringArray(c.getString(c.getColumnIndexOrThrow("documents_json"))),
                        scamAlertsNp = parseJsonStringArray(c.getString(c.getColumnIndexOrThrow("scam_alerts_json"))),
                        sourceAuthority = c.getString(c.getColumnIndexOrThrow("source_authority")),
                        sourceUrl = c.getString(c.getColumnIndexOrThrow("source_url")),
                        lastVerifiedAt = c.getString(c.getColumnIndexOrThrow("last_verified_at")),
                        verificationStatus = c.getString(c.getColumnIndexOrThrow("verification_status"))
                    )
                )
            }
        }
        return list
    }

    fun getNepalStatutoryFees(): List<LegalFeeInfo> {
        val db = contentDb ?: return emptyList()
        val list = mutableListOf<LegalFeeInfo>()
        db.rawQuery("SELECT * FROM legal_fees ORDER BY fee_id ASC", null).use { c ->
            while (c.moveToNext()) {
                val amtIdx = c.getColumnIndexOrThrow("amount_minor")
                list.add(
                    LegalFeeInfo(
                        feeId = c.getString(c.getColumnIndexOrThrow("fee_id")),
                        countryIso2 = c.getString(c.getColumnIndexOrThrow("country_iso2")),
                        pathwayType = c.getString(c.getColumnIndexOrThrow("pathway_type")),
                        labelNp = c.getString(c.getColumnIndexOrThrow("label_np")),
                        labelEn = c.getString(c.getColumnIndexOrThrow("label_en")),
                        currencyCode = c.getString(c.getColumnIndexOrThrow("currency_code")),
                        amountMinor = if (c.isNull(amtIdx)) null else c.getLong(amtIdx),
                        isEstimate = c.getInt(c.getColumnIndexOrThrow("is_estimate")) == 1,
                        notesNp = c.getString(c.getColumnIndexOrThrow("notes_np")),
                        sourceAuthority = c.getString(c.getColumnIndexOrThrow("source_authority")),
                        sourceUrl = c.getString(c.getColumnIndexOrThrow("source_url")),
                        lastVerifiedAt = c.getString(c.getColumnIndexOrThrow("last_verified_at")),
                        verificationStatus = c.getString(c.getColumnIndexOrThrow("verification_status"))
                    )
                )
            }
        }
        return list
    }

    fun getNepalAuthorities(): List<NepalAuthorityInfo> {
        val db = contentDb ?: return emptyList()
        val list = mutableListOf<NepalAuthorityInfo>()
        db.rawQuery("SELECT * FROM nepal_authorities ORDER BY authority_id ASC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    NepalAuthorityInfo(
                        authorityId = c.getString(c.getColumnIndexOrThrow("authority_id")),
                        nameNp = c.getString(c.getColumnIndexOrThrow("name_np")),
                        nameEn = c.getString(c.getColumnIndexOrThrow("name_en")),
                        primaryUrl = c.getString(c.getColumnIndexOrThrow("primary_url")),
                        secondaryUrl = c.getString(c.getColumnIndexOrThrow("secondary_url")),
                        smsShortcode = c.getString(c.getColumnIndexOrThrow("sms_shortcode")),
                        smsFormatNp = c.getString(c.getColumnIndexOrThrow("sms_format_np")),
                        hotline = c.getString(c.getColumnIndexOrThrow("hotline")),
                        governingLawNp = c.getString(c.getColumnIndexOrThrow("governing_law_np"))
                    )
                )
            }
        }
        return list
    }

    fun getOfficialDomains(): Set<String> {
        val db = contentDb ?: return emptySet()
        val set = mutableSetOf<String>()
        db.rawQuery("SELECT domain FROM official_domains", null).use { c ->
            while (c.moveToNext()) set.add(c.getString(0).lowercase())
        }
        return set
    }

    fun isChecklistChecked(itemKey: String): Boolean {
        val db = userDb ?: return false
        return db.rawQuery("SELECT checked FROM user_checklists WHERE item_key = ?", arrayOf(itemKey)).use { c ->
            c.moveToFirst() && c.getInt(0) == 1
        }
    }

    fun setChecklistChecked(itemKey: String, checked: Boolean) {
        userDb?.execSQL(
            "INSERT OR REPLACE INTO user_checklists(item_key, checked) VALUES (?, ?)",
            arrayOf<Any>(itemKey, if (checked) 1 else 0)
        )
    }

    private fun parseJsonStringArray(raw: String): List<String> {
        val arr = JSONArray(raw)
        return List(arr.length()) { idx -> arr.getString(idx) }
    }
}
