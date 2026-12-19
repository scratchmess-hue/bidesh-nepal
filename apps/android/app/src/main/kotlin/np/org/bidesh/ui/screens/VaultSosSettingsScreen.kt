package np.org.bidesh.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import np.org.bidesh.data.PackRepository
import np.org.bidesh.domain.BikramSambatCalendar
import np.org.bidesh.domain.EncryptedVaultManager
import np.org.bidesh.domain.PassportValidityStatus
import np.org.bidesh.ui.theme.AppThemeMode
import np.org.bidesh.ui.theme.BideshColors
import java.io.File
import java.time.LocalDate

@Composable
fun VaultSosSettingsScreen(
    repo: PackRepository,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    showEnglishTerms: Boolean,
    onShowEnglishTermsChange: (Boolean) -> Unit,
    devanagariDigits: Boolean,
    onDevanagariDigitsChange: (Boolean) -> Unit,
    enableShaders: Boolean,
    onEnableShadersChange: (Boolean) -> Unit,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    ttsEnabled: Boolean,
    onTtsEnabledChange: (Boolean) -> Unit,
    ttsRate: Float,
    onTtsRateChange: (Float) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("सुरक्षित भल्ट") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("SOS र दूतावास") })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("सेटिङ र स्रोत") })
        }
        when (subTab) {
            0 -> VaultSubscreen()
            1 -> SosEmbassySubscreen(repo)
            else -> SettingsAndProvenanceSubscreen(
                repo = repo,
                themeMode = themeMode,
                onThemeChange = onThemeChange,
                showEnglishTerms = showEnglishTerms,
                onShowEnglishTermsChange = onShowEnglishTermsChange,
                devanagariDigits = devanagariDigits,
                onDevanagariDigitsChange = onDevanagariDigitsChange,
                enableShaders = enableShaders,
                onEnableShadersChange = onEnableShadersChange,
                fontScale = fontScale,
                onFontScaleChange = onFontScaleChange,
                ttsEnabled = ttsEnabled,
                onTtsEnabledChange = onTtsEnabledChange,
                ttsRate = ttsRate,
                onTtsRateChange = onTtsRateChange
            )
        }
    }
}

@Composable
private fun VaultSubscreen() {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var passportExpiryText by remember { mutableStateOf("2027-08-15") }
    var watermarkAgency by remember { mutableStateOf("UAE / VFS") }
    var vaultFiles by remember { mutableStateOf(EncryptedVaultManager.listVaultFiles(context)) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    val name = (uri.lastPathSegment ?: "doc_${System.currentTimeMillis()}").replace("/", "_")
                    EncryptedVaultManager.encryptToVault(context, name, bytes)
                    vaultFiles = EncryptedVaultManager.listVaultFiles(context)
                    statusMsg = "AES-256 इन्क्रिप्ट गरी भल्टमा सुरक्षित गरियो।"
                }
            }
        }
    }

    val validity = remember(passportExpiryText) {
        runCatching { LocalDate.parse(passportExpiryText.trim()) }.getOrNull()?.let {
            BikramSambatCalendar.evaluatePassportValidity(it)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("AES-256 सुरक्षित कागजात भल्ट", style = MaterialTheme.typography.titleLarge)
        Text("तपाईंका कागजातहरू फोनभित्रै AES-256 बाट इन्क्रिप्ट हुन्छन् (शून्य क्लाउड अपलोड)।", style = MaterialTheme.typography.bodyMedium)

        // Passport 6-Month Expiry Guardian
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("राहदानी म्याद रक्षक (६-महिना नियम)", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = passportExpiryText,
                    onValueChange = { passportExpiryText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("राहदानी म्याद सकिने मिति (YYYY-MM-DD)") }
                )
                val validityText = when (validity) {
                    PassportValidityStatus.EXPIRED -> "म्याद समाप्त भइसकेको छ — तुरुन्त राहदानी विभागमा नवीकरण गर्नुहोस्!" to BideshColors.CrimsonAlert
                    PassportValidityStatus.REJECT_RISK_UNDER_6_MONTHS -> "चेतावनी: ६ महिनाभन्दा कम म्याद छ — धेरै देशले भिसा अस्वीकार गर्छन्!" to BideshColors.CrimsonAlert
                    PassportValidityStatus.RENEW_SOON_6_TO_9_MONTHS -> "सावधानी: ९ महिनाभन्दा कम म्याद छ — छिट्टै नवीकरण योजना बनाउनुहोस्।" to BideshColors.AmberCaution
                    PassportValidityStatus.VALID_OVER_9_MONTHS -> "सुरक्षित: ९ महिनाभन्दा बढी म्याद बाँकी छ।" to BideshColors.EmeraldVerified
                    null -> "सही मिति ढाँचा (YYYY-MM-DD) हाल्नुहोस्।" to MaterialTheme.colorScheme.onSurface
                }
                Text(validityText.first, color = validityText.second, fontWeight = FontWeight.SemiBold)
            }
        }

        if (!unlocked) {
            Button(
                onClick = {
                    val activity = context as? FragmentActivity
                    val bm = BiometricManager.from(context)
                    val canAuth = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                    if (activity != null && canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                        val prompt = BiometricPrompt(
                            activity,
                            ContextCompat.getMainExecutor(context),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    unlocked = true
                                }
                            }
                        )
                        val info = BiometricPrompt.PromptInfo.Builder()
                            .setTitle("विदेश भल्ट अनलक गर्नुहोस्")
                            .setSubtitle("तपाईंका इन्क्रिप्टेड कागजात खोल्न बायोमेट्रिक वा पिन प्रयोग गर्नुहोस्")
                            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                            .build()
                        prompt.authenticate(info)
                    } else {
                        unlocked = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BideshColors.PassportMaroon)
            ) {
                Text("भल्ट अनलक गर्नुहोस् (Biometric / PIN)")
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { docPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("कागजात थप्नुहोस्")
                }
                OutlinedButton(
                    onClick = {
                        EncryptedVaultManager.panicWipeVault(context)
                        vaultFiles = emptyList()
                        statusMsg = "भल्टका सबै फाइल सुरक्षित रूपमा मेटाइयो (Panic Wipe)।"
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BideshColors.CrimsonAlert)
                ) {
                    Text("सबै मेटाउनुहोस्")
                }
            }

            OutlinedTextField(
                value = watermarkAgency,
                onValueChange = { watermarkAgency = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("वाटरमार्क प्रयोजन (जस्तै: UAE / VFS / Australia)") }
            )

            statusMsg?.let { Text(it, color = BideshColors.EmeraldVerified, fontWeight = FontWeight.Bold) }

            vaultFiles.forEach { encFile ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(encFile.name.removeSuffix(".enc"), modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = {
                            runCatching {
                                val plain = EncryptedVaultManager.decryptFromVault(encFile)
                                val bmp = BitmapFactory.decodeByteArray(plain, 0, plain.size)
                                val today = BikramSambatCalendar.todayKathmanduAd().toString()
                                val exportFile = if (bmp != null) {
                                    val marked = EncryptedVaultManager.applyAntiMisuseWatermark(bmp, watermarkAgency, today)
                                    val out = File(File(context.filesDir, "exports").apply { mkdirs() }, "watermarked_${System.currentTimeMillis()}.png")
                                    out.outputStream().use { marked.compress(Bitmap.CompressFormat.PNG, 95, it) }
                                    out
                                } else {
                                    val out = File(File(context.filesDir, "exports").apply { mkdirs() }, encFile.name.removeSuffix(".enc"))
                                    out.writeBytes(plain)
                                    out
                                }
                                val uri = FileProvider.getUriForFile(context, "np.org.bidesh.fileprovider", exportFile)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = if (bmp != null) "image/png" else "*/*"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "वाटरमार्कसहित सेयर गर्नुहोस्"))
                            }
                        }) {
                            Text("वाटरमार्क निर्यात")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SosEmbassySubscreen(repo: PackRepository) {
    val context = LocalContext.current
    val authorities = remember { repo.getNepalAuthorities() }
    val missions = remember { repo.getAllMissions() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("आपतकालीन र नेपाली दूतावास निर्देशिका", style = MaterialTheme.typography.titleLarge)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = BideshColors.CrimsonAlert.copy(alpha = 0.08f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("नेपाल सरकारका प्रमाणित आपतकालीन हटलाइन", fontWeight = FontWeight.Bold, color = BideshColors.CrimsonAlert)
                Text("• कन्सुलर सेवा विभाग (उद्धार): ११५२ (nepalconsular.gov.np)")
                Text("• सामाजिक सुरक्षा कोष (SSF): १११६ / ०१-५९७००१६ / WhatsApp-Viber: ९८५१३५१७५४")
                Text("• DoFE SMS जाँच: ३४००१ (LT <Lot_No> वा PP <Passport_No>)")
                Text("• नेपाल प्रहरी: १०० | साइबर ब्यूरो: cyberbureau.nepalpolice.gov.np")
            }
        }

        Text("नेपालका वैधानिक निकायहरू", style = MaterialTheme.typography.titleMedium)
        authorities.forEach { a ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(a.nameNp, fontWeight = FontWeight.Bold)
                    Text(a.governingLawNp, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.primaryUrl))) }
                    }) {
                        Text("आधिकारिक पोर्टल खोल्नुहोस्")
                    }
                }
            }
        }

        Text("विदेशस्थित नेपाली राजदूतावास र नियोगहरू (${missions.size})", style = MaterialTheme.typography.titleMedium)
        missions.forEach { m ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(m.nameNp, fontWeight = FontWeight.Bold)
                    Text("${m.cityNp} (${m.cityEn}) • ${m.hostCountryIso2}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun SettingsAndProvenanceSubscreen(
    repo: PackRepository,
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit,
    showEnglishTerms: Boolean,
    onShowEnglishTermsChange: (Boolean) -> Unit,
    devanagariDigits: Boolean,
    onDevanagariDigitsChange: (Boolean) -> Unit,
    enableShaders: Boolean,
    onEnableShadersChange: (Boolean) -> Unit,
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
    ttsEnabled: Boolean,
    onTtsEnabledChange: (Boolean) -> Unit,
    ttsRate: Float,
    onTtsRateChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val vState = repo.verificationState
    var backupPass by remember { mutableStateOf("") }
    var backupStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("सेटिङ र डाटा प्याक प्रबन्धक", style = MaterialTheme.typography.titleLarge)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("अफलाइन डाटा प्याक प्रमाणिकता", fontWeight = FontWeight.Bold)
                Text("संस्करण: ${vState.packVersion} | अद्यावधिक मिति: ${vState.lastVerifiedAt}")
                Text("SHA-256: ${vState.sha256Short}... | देश संख्या: ${vState.countriesCount}")
                Text(
                    text = if (vState.signatureVerified) "Ed25519 डिजिटल हस्ताक्षर प्रमाणित ✓" else "हस्ताक्षर जाँच असफल!",
                    color = if (vState.signatureVerified) BideshColors.EmeraldVerified else BideshColors.CrimsonAlert,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text("थिम (Theme)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = themeMode == AppThemeMode.PASSPORT_DAYLIGHT, onClick = { onThemeChange(AppThemeMode.PASSPORT_DAYLIGHT) }, label = { Text("राहदानी उज्यालो") })
            FilterChip(selected = themeMode == AppThemeMode.MIDNIGHT_FLIGHT, onClick = { onThemeChange(AppThemeMode.MIDNIGHT_FLIGHT) }, label = { Text("रात्रि उडान (Dark)") })
            FilterChip(selected = themeMode == AppThemeMode.HIGH_CONTRAST, onClick = { onThemeChange(AppThemeMode.HIGH_CONTRAST) }, label = { Text("उच्च कन्ट्रास्ट") })
        }

        SettingSwitchRow("आधिकारिक अंग्रेजी शब्द पनि देखाउनुहोस्", showEnglishTerms, onShowEnglishTermsChange)
        SettingSwitchRow("देवनागरी अंक (१,२३४) प्रयोग गर्नुहोस्", devanagariDigits, onDevanagariDigitsChange)
        SettingSwitchRow("AGSL गोल्ड फोइल र ३डी ग्लोब सेडर", enableShaders, onEnableShadersChange)
        SettingSwitchRow("नेपाली आवाज सहायता (TTS)", ttsEnabled, onTtsEnabledChange)

        Text("अक्षरको आकार: ${(fontScale * 100).toInt()}%")
        Slider(value = fontScale, onValueChange = onFontScaleChange, valueRange = 0.9f..1.4f)

        Text("आवाजको गति: ${String.format("%.2f", ttsRate)}x")
        Slider(value = ttsRate, onValueChange = onTtsRateChange, valueRange = 0.6f..1.4f)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("इन्क्रिप्टेड ब्याकअप (.bideshbackup)", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = backupPass,
                    onValueChange = { backupPass = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("ब्याकअप पासवर्ड") }
                )
                Button(
                    onClick = {
                        if (backupPass.length >= 6) {
                            val file = EncryptedVaultManager.exportPasswordEncryptedBackup(
                                context,
                                backupPass,
                                """{"pack":"${vState.packVersion}","exported":"${BikramSambatCalendar.todayKathmanduAd()}"}""".toByteArray()
                            )
                            backupStatus = "ब्याकअप तयार भयो: ${file.name}"
                        } else {
                            backupStatus = "कम्तीमा ६ अक्षरको पासवर्ड राख्नुहोस्।"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("इन्क्रिप्टेड ब्याकअप बनाउनुहोस्")
                }
                backupStatus?.let { Text(it, color = BideshColors.EmeraldVerified) }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("स्रोत र कानूनी सूचना (Provenance & Non-Affiliation)", fontWeight = FontWeight.Bold)
                Text(
                    "विदेश (BIDESH) एक स्वतन्त्र नागरिक सचेतना र मार्गदर्शन प्लेटफर्म हो। यो नेपाल सरकार वा कुनै विदेशी दूतावाससँग आबद्ध छैन। सबै तथ्याङ्क DoFE, FEB, SSF, MoEST NOC, MoFA Nepal र सम्बन्धित देशका प्रमाणित .gov पोर्टलबाट संकलित छन्।",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
