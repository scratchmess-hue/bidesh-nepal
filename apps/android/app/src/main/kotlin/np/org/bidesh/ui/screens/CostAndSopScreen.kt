package np.org.bidesh.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import np.org.bidesh.data.CountryInfo
import np.org.bidesh.data.PackRepository
import np.org.bidesh.domain.CurrencyEngine
import np.org.bidesh.domain.SopLintResult
import np.org.bidesh.domain.SopLinterEngine
import np.org.bidesh.ui.theme.BideshColors

@Composable
fun CostAndSopScreen(
    repo: PackRepository,
    preselectedCountry: CountryInfo?,
    devanagariDigits: Boolean,
    onSpeak: (String) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("खर्च र एजेन्ट अडिट") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("SOP र कागजात स्टुडियो") })
        }
        if (subTab == 0) {
            CostAuditorSubscreen(repo, preselectedCountry, devanagariDigits, onSpeak)
        } else {
            SopStudioSubscreen()
        }
    }
}

@Composable
private fun CostAuditorSubscreen(
    repo: PackRepository,
    preselectedCountry: CountryInfo?,
    devanagariDigits: Boolean,
    onSpeak: (String) -> Unit
) {
    val statutoryFees = remember { repo.getNepalStatutoryFees() }
    val pathways = listOf("म्यानपावर", "व्यक्तिगत", "G2G (EPS कोरिया)", "विद्यार्थी", "भ्रमण")
    var selectedPathway by remember { mutableStateOf(pathways[0]) }
    var customRateText by remember { mutableStateOf("") }
    var agentDemandNprText by remember { mutableStateOf("") }

    val verifiedTotalMinor = remember(statutoryFees, selectedPathway) {
        statutoryFees
            .filter { it.amountMinor != null && (it.pathwayType == "all" || (selectedPathway == "म्यानपावर" && it.pathwayType == "work")) }
            .sumOf { it.amountMinor ?: 0L }
    }

    val agentDemandMinor = (agentDemandNprText.toLongOrNull() ?: 0L) * 100L
    val auditResult = remember(verifiedTotalMinor, agentDemandMinor, devanagariDigits) {
        if (agentDemandMinor > 0L) CurrencyEngine.auditAgentDemand(verifiedTotalMinor, agentDemandMinor, devanagariDigits) else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "खर्च र शुल्क क्याल्कुलेटर" + (preselectedCountry?.let { " — ${it.nameNp}" } ?: ""),
            style = MaterialTheme.typography.titleLarge
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pathways.take(3).forEach { p ->
                FilterChip(selected = selectedPathway == p, onClick = { selectedPathway = p }, label = { Text(p) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pathways.drop(3).forEach { p ->
                FilterChip(selected = selectedPathway == p, onClick = { selectedPathway = p }, label = { Text(p) })
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("नेपाल तर्फको आधिकारिक / वैधानिक शुल्क (Provenance Tagged)", fontWeight = FontWeight.Bold)
                statutoryFees.forEach { fee ->
                    val valStr = if (fee.amountMinor != null) {
                        CurrencyEngine.formatNpr(fee.amountMinor, devanagariDigits)
                    } else {
                        "आधिकारिक पोर्टलमा यकिन गर्नुहोस्"
                    }
                    Text("• ${fee.labelNp}: $valStr", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    text = "प्रमाणित न्यूनतम वैधानिक योग: ${CurrencyEngine.formatNpr(verifiedTotalMinor, devanagariDigits)}",
                    fontWeight = FontWeight.Bold,
                    color = BideshColors.PassportMaroon
                )
            }
        }

        OutlinedTextField(
            value = customRateText,
            onValueChange = { customRateText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            label = { Text("NRB विनिमय दर (अफलाइन म्यानुअल समायोजन — ऐच्छिक)") }
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("एजेन्ट शुल्क तुलना (Overcharge Auditor)", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = agentDemandNprText,
                    onValueChange = { agentDemandNprText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("एजेन्ट/कन्सल्टेन्सीले मागेको कुल रकम (NPR मा)") }
                )
                auditResult?.let { res ->
                    val color = if (res.isOvercharging) BideshColors.CrimsonAlert else BideshColors.EmeraldVerified
                    Text(res.summaryNp, color = color, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { onSpeak(res.summaryNp) }) {
                        Text("सुन्नुहोस्")
                    }
                }
            }
        }
    }
}

@Composable
private fun SopStudioSubscreen() {
    val context = LocalContext.current
    val modules = listOf(
        "AU_GS" to "Australia GS (१५० शब्द/खण्ड)",
        "CA_SOP" to "Canada SOP",
        "UK_PS" to "UK Personal Statement",
        "US_F1" to "USA F-1 Study Plan",
        "SCHENGEN" to "Schengen Cover + Itinerary",
        "JP_SSW" to "Japan COE / SSW Reason"
    )
    var selectedMod by remember { mutableStateOf("AU_GS") }
    var applicantName by remember { mutableStateOf("") }
    var passportNo by remember { mutableStateOf("") }
    var university by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var gradYearText by remember { mutableStateOf("2024") }

    val sectionTexts = remember { mutableStateMapOf<String, String>() }
    var lintResult by remember { mutableStateOf<SopLintResult?>(null) }
    var exportedPath by remember { mutableStateOf<String?>(null) }

    val activeSections = remember(selectedMod) {
        when (selectedMod) {
            "AU_GS" -> listOf(
                "1. Current Circumstances (Family & Ties in Nepal)",
                "2. Why This Course, University & Australia",
                "3. Career Value & Return to Nepal Plan",
                "4. Study History / Gap Explanation",
                "5. Additional Relevant Information"
            )
            else -> listOf(
                "1. Introduction & Academic Background",
                "2. Why This Program & Institution",
                "3. Financial Clarity & Home Ties to Nepal"
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SOP र Genuine Student (GS) स्टुडियो", style = MaterialTheme.typography.titleLarge)
        Text("आफ्नै वास्तविक तथ्यमा आधारित निवेदन लेख्नुहोस् — नक्कली टेम्प्लेट प्रयोग नगर्नुहोस्।", style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            modules.take(3).forEach { (id, label) ->
                FilterChip(selected = selectedMod == id, onClick = { selectedMod = id }, label = { Text(label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            modules.drop(3).forEach { (id, label) ->
                FilterChip(selected = selectedMod == id, onClick = { selectedMod = id }, label = { Text(label) })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = applicantName, onValueChange = { applicantName = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("पूरा नाम") })
            OutlinedTextField(value = passportNo, onValueChange = { passportNo = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("राहदानी नं.") })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = university, onValueChange = { university = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("विश्वविद्यालय/कलेज") })
            OutlinedTextField(value = course, onValueChange = { course = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("कोर्स नाम") })
        }
        OutlinedTextField(
            value = gradYearText,
            onValueChange = { gradYearText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            label = { Text("अन्तिम शैक्षिक तह उत्तीर्ण वर्ष (AD)") }
        )

        activeSections.forEach { sec ->
            val current = sectionTexts[sec] ?: ""
            val wc = SopLinterEngine.countWords(current)
            val over150 = selectedMod == "AU_GS" && wc > 150
            OutlinedTextField(
                value = current,
                onValueChange = { sectionTexts[sec] = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                isError = over150,
                label = { Text("$sec ($wc${if (selectedMod == "AU_GS") "/150" else ""} शब्द)") }
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val map = activeSections.associateWith { sectionTexts[it] ?: "" }
                    lintResult = SopLinterEngine.lintStatement(
                        moduleId = selectedMod,
                        sections = map,
                        universityName = university,
                        courseTitle = course,
                        graduationYear = gradYearText.toIntOrNull()
                    )
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = BideshColors.PassportMaroon)
            ) {
                Text("SOP गुणस्तर जाँच")
            }
            Button(
                onClick = {
                    val map = activeSections.associateWith { sectionTexts[it] ?: "" }
                    val file = SopLinterEngine.exportA4Pdf(
                        context = context,
                        title = "Statement of Purpose / GS ($selectedMod)",
                        applicantName = applicantName,
                        passportNumber = passportNo,
                        sections = map
                    )
                    exportedPath = file.name
                    val uri = FileProvider.getUriForFile(context, "np.org.bidesh.fileprovider", file)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "A4 PDF सेयर गर्नुहोस्")) }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("A4 PDF निर्यात")
            }
        }

        exportedPath?.let {
            Text("A4 PDF सुरक्षित भयो: $it", color = BideshColors.EmeraldVerified, fontWeight = FontWeight.Bold)
        }

        lintResult?.let { res ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("कुल शब्द: ${res.totalWords}", fontWeight = FontWeight.Bold)
                    if (res.warnings.isEmpty()) {
                        Text("कुनै प्रमुख त्रुटि भेटिएन! तैपनि पठाउनुअघि तथ्य र मिति एकपटक पढ्नुहोस्।", color = BideshColors.EmeraldVerified)
                    } else {
                        res.warnings.forEach { w ->
                            Text("• ${w.messageNp}", color = if (w.severity == "HIGH") BideshColors.CrimsonAlert else BideshColors.AmberCaution)
                        }
                    }
                }
            }
        }
    }
}
