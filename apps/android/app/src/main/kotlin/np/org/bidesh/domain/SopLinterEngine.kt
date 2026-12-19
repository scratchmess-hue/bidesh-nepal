package np.org.bidesh.domain

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File

data class SopLintWarning(
    val code: String,
    val severity: String, // HIGH | MEDIUM
    val messageNp: String
)

data class SopLintResult(
    val totalWords: Int,
    val warnings: List<SopLintWarning>
)

object SopLinterEngine {
    private val CLICHES = listOf(
        "world-class education",
        "multicultural environment",
        "since my childhood i dreamed",
        "golden opportunity",
        "stepping stone",
        "hub of education",
        "ever since i was a child"
    )

    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("""\s+""")).size
    }

    fun lintStatement(
        moduleId: String,
        sections: Map<String, String>,
        universityName: String,
        courseTitle: String,
        graduationYear: Int? = null,
        currentYear: Int = 2026
    ): SopLintResult {
        val warnings = mutableListOf<SopLintWarning>()
        val fullText = sections.values.joinToString("\n")
        val lower = fullText.lowercase()
        val totalWords = countWords(fullText)

        // 1. Australia GS 150-word hard limit per section
        if (moduleId == "AU_GS") {
            sections.forEach { (secName, secText) ->
                val wc = countWords(secText)
                if (wc > 150) {
                    warnings.add(
                        SopLintWarning(
                            code = "GS_WORD_LIMIT_EXCEEDED",
                            severity = "HIGH",
                            messageNp = "'$secName' खण्डमा $wc शब्द भयो — अस्ट्रेलिया GS मा अधिकतम १५० शब्द मात्र अनुमति छ।"
                        )
                    )
                }
            }
        }

        // 2. Cliché / AI-Slop Detector
        val foundCliches = CLICHES.filter { lower.contains(it) }
        if (foundCliches.isNotEmpty()) {
            warnings.add(
                SopLintWarning(
                    code = "CLICHE_DETECTED",
                    severity = "MEDIUM",
                    messageNp = "सामान्य/रटान वाक्य भेटियो (${foundCliches.joinToString(", ")})। यसको सट्टा आफ्नै वास्तविक तथ्य लेख्नुहोस्।"
                )
            )
        }

        // 3. Specificity Check
        if (universityName.isNotBlank() && !lower.contains(universityName.trim().lowercase())) {
            warnings.add(
                SopLintWarning(
                    code = "MISSING_UNIVERSITY_NAME",
                    severity = "MEDIUM",
                    messageNp = "तपाईंको निवेदनमा विश्वविद्यालय/कलेजको नाम ('$universityName') उल्लेख भएको छैन।"
                )
            )
        }
        if (courseTitle.isNotBlank() && !lower.contains(courseTitle.trim().lowercase())) {
            warnings.add(
                SopLintWarning(
                    code = "MISSING_COURSE_TITLE",
                    severity = "MEDIUM",
                    messageNp = "तपाईंको निवेदनमा कोर्सको नाम ('$courseTitle') उल्लेख भएको छैन।"
                )
            )
        }
        if (!lower.contains("nepal") && !lower.contains("home country") && !lower.contains("return")) {
            warnings.add(
                SopLintWarning(
                    code = "MISSING_HOME_TIES",
                    severity = "HIGH",
                    messageNp = "अध्ययनपछि नेपाल फर्कने योजना (Home Ties / Career in Nepal) स्पष्ट लेख्नुहोस् — यो भिसा स्वीकृतिका लागि अत्यन्त महत्वपूर्ण हुन्छ।"
                )
            )
        }

        // 4. Date & Gap Consistency Check
        if (graduationYear != null && (currentYear - graduationYear) >= 1 && !lower.contains("gap") && !lower.contains("work") && !lower.contains("experience")) {
            warnings.add(
                SopLintWarning(
                    code = "UNEXPLAINED_STUDY_GAP",
                    severity = "HIGH",
                    messageNp = "उत्तीर्ण वर्ष ($graduationYear) र हालको वर्ष ($currentYear) बीचको ग्याप (Study/Work Gap) बारे निवेदनमा स्पष्टीकरण लेखिएको छैन।"
                )
            )
        }

        return SopLintResult(totalWords = totalWords, warnings = warnings)
    }

    /**
     * Generates a clean embassy-ready A4 PDF locally on-device using android.graphics.pdf.PdfDocument.
     */
    fun exportA4Pdf(
        context: Context,
        title: String,
        applicantName: String,
        passportNumber: String,
        sections: Map<String, String>
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 72dpi
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint().apply { textSize = 15f; isFakeBoldText = true }
        val headPaint = Paint().apply { textSize = 12f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 10.5f }

        var y = 52f
        val margin = 48f
        val maxWidth = pageWidth - margin * 2

        canvas.drawText(title, margin, y, titlePaint)
        y += 20f
        canvas.drawText("Applicant: ${applicantName.ifBlank { "N/A" }}   |   Passport: ${passportNumber.ifBlank { "N/A" }}", margin, y, bodyPaint)
        y += 24f

        fun newPageIfNeeded(needed: Float) {
            if (y + needed > pageHeight - 48f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 52f
            }
        }

        for ((secTitle, secBody) in sections) {
            if (secBody.isBlank()) continue
            newPageIfNeeded(36f)
            canvas.drawText(secTitle, margin, y, headPaint)
            y += 16f

            val words = secBody.trim().split(Regex("""\s+"""))
            var line = StringBuilder()
            for (w in words) {
                val candidate = if (line.isEmpty()) w else "$line $w"
                if (bodyPaint.measureText(candidate) > maxWidth) {
                    newPageIfNeeded(16f)
                    canvas.drawText(line.toString(), margin, y, bodyPaint)
                    y += 14f
                    line = StringBuilder(w)
                } else {
                    line = StringBuilder(candidate)
                }
            }
            if (line.isNotEmpty()) {
                newPageIfNeeded(16f)
                canvas.drawText(line.toString(), margin, y, bodyPaint)
                y += 14f
            }
            y += 10f
        }

        doc.finishPage(page)
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, "BIDESH_SOP_${System.currentTimeMillis()}.pdf")
        outFile.outputStream().use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
