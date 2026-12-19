package np.org.bidesh

import np.org.bidesh.domain.SopLinterEngine
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Phase6SopLinterTest {
    @Test
    fun australiaGs150WordLimitAndClicheCheck() {
        val over150 = (1..160).joinToString(" ") { "word$it" }
        val result = SopLinterEngine.lintStatement(
            moduleId = "AU_GS",
            sections = mapOf("Section 1" to "$over150 world-class education"),
            universityName = "University of Sydney",
            courseTitle = "Master of IT",
            graduationYear = 2022,
            currentYear = 2026
        )
        assertTrue(result.warnings.any { it.code == "GS_WORD_LIMIT_EXCEEDED" })
        assertTrue(result.warnings.any { it.code == "CLICHE_DETECTED" })
        assertTrue(result.warnings.any { it.code == "MISSING_UNIVERSITY_NAME" })
        assertTrue(result.warnings.any { it.code == "MISSING_HOME_TIES" })
        assertTrue(result.warnings.any { it.code == "UNEXPLAINED_STUDY_GAP" })
    }
}
