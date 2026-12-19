package np.org.bidesh.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import np.org.bidesh.data.PackRepository
import np.org.bidesh.domain.ForensicScanReport
import np.org.bidesh.domain.ForensicScannerEngine
import np.org.bidesh.domain.ForensicSeverity
import np.org.bidesh.domain.ForensicVerdictLevel
import np.org.bidesh.domain.GuidedChecklistAnswers
import np.org.bidesh.domain.PdfMetadataInfo
import np.org.bidesh.ui.shaders.BideshShaders
import np.org.bidesh.ui.theme.BideshColors

@Composable
fun RedFlagScannerScreen(
    repo: PackRepository,
    enableShaders: Boolean,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val officialDomains = remember { repo.getOfficialDomains() }

    var inputText by remember { mutableStateOf("") }
    var qrText by remember { mutableStateOf("") }
    var pdfMeta by remember { mutableStateOf<PdfMetadataInfo?>(null) }
    var pdfName by remember { mutableStateOf<String?>(null) }
    var checklist by remember { mutableStateOf(GuidedChecklistAnswers()) }
    var report by remember { mutableStateOf<ForensicScanReport?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    pdfMeta = ForensicScannerEngine.inspectPdfBytes(bytes)
                    pdfName = uri.lastPathSegment ?: "selected.pdf"
                }
            }
        }
    }

    val scanAnim = rememberInfiniteTransition(label = "scanBeam")
    val timeSec by scanAnim.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "scanTime"
    )
    var reticleSize by remember { mutableStateOf(IntSize(600, 140)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("विदेश ठगी जाँच इन्जिन (१००% अफलाइन)", style = MaterialTheme.typography.titleLarge)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .onSizeChanged { reticleSize = it }
                .background(
                    BideshShaders.forensicScannerBrush(
                        reticleSize.width.toFloat(),
                        reticleSize.height.toFloat(),
                        timeSec,
                        enableShaders
                    )
                )
                .padding(14.dp)
        ) {
            Column(modifier = Modifier.align(Alignment.CenterStart)) {
                Text(
                    text = "फरेन्सिक जाँच सक्रिय • क्लाउड अपलोड शून्य",
                    color = BideshColors.SoftGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "तपाईंको राहदानी र भिसा डाटा फोनबाट बाहिर जाँदैन। अफलाइन गणित र कानुनी नियमबाट मात्र जाँच हुन्छ।",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = BideshColors.PassportMaroon)
            ) {
                Text(if (pdfName == null) "PDF फाइल छान्नुहोस्" else "PDF: ${pdfName!!.take(14)}")
            }
            OutlinedButton(
                onClick = {
                    // Load sample scam vector for quick demonstration
                    inputText = "Offer Letter from Embassy Visa Officer (embassy.uae.official@gmail.com). Visit visa ma gayera work visa change garne. Send fee to personal eSewa 9800000000."
                    qrText = "https://icp-uae-check.com/verify?id=123"
                }
            ) {
                Text("नमुना परीक्षण")
            }
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            label = { Text("भिसा/अफरको पाठ, MRZ लाइन वा इमेल यहाँ पेस्ट गर्नुहोस्") }
        )

        OutlinedTextField(
            value = qrText,
            onValueChange = { qrText = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("QR कोडबाट आएको URL वा टेक्स्ट (वैकल्पिक)") }
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("मानवीय जाँच सूची (४ द्रुत प्रश्न)", style = MaterialTheme.typography.titleMedium)
                ChecklistRow("एजेन्टले आधिकारिक रसिद बिना नगद मागेको छ?", checklist.cashWithoutReceipt) {
                    checklist = checklist.copy(cashWithoutReceipt = it)
                }
                ChecklistRow("एजेन्टले DoFE लट (LT) नम्बर दिन अस्वीकार गरेको छ?", checklist.refusedLtNumber) {
                    checklist = checklist.copy(refusedLtNumber = it)
                }
                ChecklistRow("भिजिट भिसामा काम गर्न पठाउने भनिएको छ?", checklist.visitVisaWorkPromise) {
                    checklist = checklist.copy(visitVisaWorkPromise = it)
                }
                ChecklistRow("तपाईंले यो भिसा आफैँ सरकारी वेबसाइटमा हेर्नुभएको छैन?", checklist.notVerifiedOnGovPortal) {
                    checklist = checklist.copy(notVerifiedOnGovPortal = it)
                }
            }
        }

        Button(
            onClick = {
                report = ForensicScannerEngine.analyzeDocument(
                    rawText = inputText,
                    qrPayloads = listOf(qrText),
                    officialDomains = officialDomains,
                    pdfMeta = pdfMeta,
                    checklist = checklist
                )
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = BideshColors.HimalayanSlate)
        ) {
            Text("अफलाइन फरेन्सिक जाँच सुरु गर्नुहोस्")
        }

        report?.let { res ->
            val bannerColor = when (res.verdict) {
                ForensicVerdictLevel.HIGH_RISK_DETECTED -> BideshColors.CrimsonAlert
                ForensicVerdictLevel.CAUTION_INCOMPLETE_EVIDENCE -> BideshColors.AmberCaution
                ForensicVerdictLevel.NO_DIRECT_RED_FLAGS_MUST_VERIFY_OFFICIALLY -> Color(0xFF0369A1)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = bannerColor.copy(alpha = 0.12f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(res.headlineNp, color = bannerColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "नोट: अफलाइन स्क्यानरले '१००% सक्कली' प्रमाणित गर्दैन — सधैँ आधिकारिक सरकारी पोर्टल वा ३४००१ SMS मा रुजु गर्नुहोस्।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = { onSpeak(res.headlineNp) }) {
                        Text("नतिजा आवाजमा सुन्नुहोस्")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val smsBody = when {
                                    res.extractedLotNo != null -> "LT ${res.extractedLotNo}"
                                    res.extractedPassportNo != null -> "PP ${res.extractedPassportNo}"
                                    else -> "LT "
                                }
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:34001")).apply {
                                    putExtra("sms_body", smsBody)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("DoFE ३४००१ SMS")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://cyberbureau.nepalpolice.gov.np/")))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("साइबर ब्यूरो उजुरी")
                        }
                    }
                }
            }

            res.flags.forEach { f ->
                val col = when (f.severity) {
                    ForensicSeverity.CRITICAL_RED_FLAG -> BideshColors.CrimsonAlert
                    ForensicSeverity.HIGH_RISK -> BideshColors.AmberCaution
                    ForensicSeverity.CAUTION -> Color(0xFF0284C7)
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(f.titleNp, color = col, fontWeight = FontWeight.Bold)
                        Text(f.explanationNp)
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                            Text("प्रमाण: ${f.evidenceSnippet}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(6.dp))
                        }
                        Text("कानुनी आधार: ${f.legalBasisNp}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, onCheckedChange = onChanged)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
