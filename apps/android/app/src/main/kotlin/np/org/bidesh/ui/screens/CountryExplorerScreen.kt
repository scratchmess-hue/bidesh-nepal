package np.org.bidesh.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import np.org.bidesh.data.CountryInfo
import np.org.bidesh.data.PackRepository
import np.org.bidesh.domain.CurrencyEngine
import np.org.bidesh.ui.components.BoardingPassStepCard
import np.org.bidesh.ui.theme.BideshColors

@Composable
fun CountryExplorerScreen(
    repo: PackRepository,
    selectedCountry: CountryInfo?,
    showEnglishTerms: Boolean,
    devanagariDigits: Boolean,
    onSelectCountry: (CountryInfo?) -> Unit,
    onOpenCalculatorForCountry: (CountryInfo) -> Unit,
    onSpeak: (String) -> Unit
) {
    if (selectedCountry != null) {
        CountryDetailScreen(
            repo = repo,
            country = selectedCountry,
            showEnglishTerms = showEnglishTerms,
            devanagariDigits = devanagariDigits,
            onBack = { onSelectCountry(null) },
            onOpenCalculator = { onOpenCalculatorForCountry(selectedCountry) },
            onSpeak = onSpeak
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("सबै") }
    val filters = listOf("सबै", "प्रमुख गन्तव्य", "भिसा-फ्री/अराइभल", "एसिया", "युरोप", "उत्तर अमेरिका", "ओसियाना", "अफ्रिका")

    val allMatched = remember(searchQuery) {
        if (searchQuery.isBlank()) repo.getAllCountries() else repo.searchCountries(searchQuery)
    }
    val filtered = remember(allMatched, activeFilter) {
        when (activeFilter) {
            "प्रमुख गन्तव्य" -> allMatched.filter { it.isTopCorridor }
            "भिसा-फ्री/अराइभल" -> allMatched.filter { it.passportEntryType == "visa_free" || it.passportEntryType == "on_arrival" }
            "एसिया", "युरोप", "उत्तर अमेरिका", "ओसियाना", "अफ्रिका" -> allMatched.filter { it.continentNp == activeFilter }
            else -> allMatched
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("देश र भिसा निर्देशिका (१९५ देश)", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("खोज्नुहोस्: दुबई / dubai / Australia / जापान") }
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { f ->
                FilterChip(selected = activeFilter == f, onClick = { activeFilter = f }, label = { Text(f) })
            }
        }
        Text(
            text = "भेटिएका देशहरू: ${if (devanagariDigits) CurrencyEngine.toDevanagariDigits(filtered.size.toString()) else filtered.size}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.iso2 }) { c ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCountry(c) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (showEnglishTerms) "${c.nameNp} (${c.nameEn})" else c.nameNp,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${c.continentNp} • ${entryLabelNp(c.passportEntryType)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (c.isTopCorridor) {
                            Surface(
                                color = BideshColors.BrushedGold.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "प्रमुख",
                                    color = BideshColors.PassportMaroon,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun entryLabelNp(type: String): String = when (type) {
    "visa_free" -> "भिसा-फ्री (Visa-Free)"
    "on_arrival" -> "अन-अराइभल (On-Arrival)"
    "evisa" -> "ई-भिसा (eVisa)"
    else -> "पूर्व-भिसा आवश्यक"
}

@Composable
private fun CountryDetailScreen(
    repo: PackRepository,
    country: CountryInfo,
    showEnglishTerms: Boolean,
    devanagariDigits: Boolean,
    onBack: () -> Unit,
    onOpenCalculator: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val pathways = remember(country.iso2) { repo.getPathwaysForCountry(country.iso2) }
    val mission = remember(country.responsibleMissionId) { repo.getMissionById(country.responsibleMissionId) }
    val statutoryFees = remember { repo.getNepalStatutoryFees() }

    val tabs = listOf("भिसा प्रकार", "आवेदन प्रक्रिया", "कागजात सूची", "लागत र नियम", "आधिकारिक लिंक", "ठगी सावधानी")
    var tabIndex by remember { mutableIntStateOf(0) }
    val checkedMap = remember(country.iso2) { mutableStateMapOf<String, Boolean>() }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = BideshColors.PassportMaroon, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "<- फर्कनुहोस्",
                        color = BideshColors.SoftGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onBack() }
                    )
                    Text(
                        text = "${country.iso2} • ${country.currencyCode}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (showEnglishTerms) "${country.nameNp} (${country.nameEn})" else country.nameNp,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${country.continentNp} • ${entryLabelNp(country.passportEntryType)}",
                    color = BideshColors.SoftGold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 8.dp) {
            tabs.forEachIndexed { idx, title ->
                Tab(selected = tabIndex == idx, onClick = { tabIndex = idx }, text = { Text(title) })
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activePathway = pathways.firstOrNull()
            when (tabIndex) {
                0 -> { // भिसा प्रकारहरू
                    if (pathways.isEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("आधिकारिक सरकारी पोर्टलमा अद्यावधिक दर र भिसा नियम यकिन गर्नुहोस्", fontWeight = FontWeight.Bold)
                                Text("यस देशको विस्तृत कोरिडोर गाइड र शुल्क सम्बन्धित सरकारी पोर्टल तथा नेपाली राजदूतावास मार्फत मात्र रुजु गर्नुहोस्।")
                            }
                        }
                    } else {
                        pathways.forEach { p ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (showEnglishTerms) "${p.titleNp}\n(${p.titleEn})" else p.titleNp, style = MaterialTheme.typography.titleMedium)
                                    Text("स्रोत: ${p.sourceAuthority} (${p.lastVerifiedAt})", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                1 -> { // आवेदन प्रक्रिया (Boarding-Pass Stepper)
                    Text("नेपालभित्रको प्रक्रिया (Inside Nepal)", style = MaterialTheme.typography.titleMedium, color = BideshColors.PassportMaroon)
                    val nepalSteps = activePathway?.nepalStepsNp ?: listOf(
                        "ई-राहदानी (कम्तीमा ६ महिना म्याद) तयार गर्नुहोस्।",
                        "यदि रोजगारीका लागि हो भने DoFE FEIMS बाट श्रम स्वीकृति लिनुहोस्; अध्ययनका लागि MoEST NOC लिनुहोस्।"
                    )
                    nepalSteps.forEachIndexed { idx, step ->
                        val key = "${country.iso2}_np_$idx"
                        val checked = checkedMap[key] ?: repo.isChecklistChecked(key)
                        BoardingPassStepCard(
                            stepIndex = idx,
                            titleNp = step,
                            isCompleted = checked,
                            onToggle = {
                                checkedMap[key] = it
                                repo.setChecklistChecked(key, it)
                            },
                            onSpeak = { onSpeak(step) }
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("विदेशी दूतावास / पोर्टल प्रक्रिया", style = MaterialTheme.typography.titleMedium, color = BideshColors.PassportMaroon)
                    val foreignSteps = activePathway?.foreignStepsNp ?: listOf(
                        "सम्बन्धित देशको आधिकारिक सरकारी पोर्टलमा आवेदन र बायोमेट्रिक प्रक्रिया पूरा गर्नुहोस्।"
                    )
                    foreignSteps.forEachIndexed { idx, step ->
                        val key = "${country.iso2}_fg_$idx"
                        val checked = checkedMap[key] ?: repo.isChecklistChecked(key)
                        BoardingPassStepCard(
                            stepIndex = idx,
                            titleNp = step,
                            isCompleted = checked,
                            onToggle = {
                                checkedMap[key] = it
                                repo.setChecklistChecked(key, it)
                            },
                            onSpeak = { onSpeak(step) }
                        )
                    }
                }
                2 -> { // कागजात सूची
                    val docs = activePathway?.documentsNp ?: listOf(
                        "सक्कल ई-राहदानी (कम्तीमा ६ महिना म्याद)",
                        "आधिकारिक आवेदन फारम र आमन्त्रण/प्रवेश पत्र",
                        "आर्थिक वा रोजगार प्रमाण"
                    )
                    docs.forEachIndexed { idx, doc ->
                        val key = "${country.iso2}_doc_$idx"
                        val checked = checkedMap[key] ?: repo.isChecklistChecked(key)
                        BoardingPassStepCard(
                            stepIndex = idx,
                            titleNp = doc,
                            isCompleted = checked,
                            onToggle = {
                                checkedMap[key] = it
                                repo.setChecklistChecked(key, it)
                            }
                        )
                    }
                }
                3 -> { // लागत र नियम
                    Button(
                        onClick = onOpenCalculator,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BideshColors.PassportMaroon)
                    ) {
                        Text("यस देशको खर्च क्याल्कुलेटर र एजेन्ट अडिट खोल्नुहोस्")
                    }
                    statutoryFees.forEach { fee ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (showEnglishTerms) "${fee.labelNp} (${fee.labelEn})" else fee.labelNp, fontWeight = FontWeight.Bold)
                                val amtText = if (fee.amountMinor != null) {
                                    CurrencyEngine.formatNpr(fee.amountMinor, devanagariDigits)
                                } else {
                                    "आधिकारिक सरकारी पोर्टलमा अद्यावधिक दर यकिन गर्नुहोस्"
                                }
                                Text(amtText, color = BideshColors.PassportMaroon, fontWeight = FontWeight.SemiBold)
                                Text(fee.notesNp, style = MaterialTheme.typography.bodyMedium)
                                Text("स्रोत: ${fee.sourceAuthority} (${fee.lastVerifiedAt})", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                4 -> { // आधिकारिक लिंक र दूतावास
                    if (country.officialVisaPortalUrl != null) {
                        Button(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(country.officialVisaPortalUrl))) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("आधिकारिक सरकारी पोर्टल खोल्नुहोस्")
                        }
                        Text("URL: ${country.officialVisaPortalUrl}", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("आधिकारिक सरकारी पोर्टलमा अद्यावधिक दर र लिंक यकिन गर्नुहोस् (MoFA निर्देशिका हेर्नुहोस्)।")
                    }

                    if (mission != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("जिम्मेवार नेपाली कूटनीतिक नियोग", style = MaterialTheme.typography.titleMedium)
                                Text(mission.nameNp, fontWeight = FontWeight.Bold)
                                Text(mission.nameEn, style = MaterialTheme.typography.bodyMedium)
                                Text("शहर: ${mission.cityNp} (${mission.cityEn})")
                                if (mission.officialPortalUrl != null) {
                                    OutlinedButton(onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mission.officialPortalUrl))) }
                                    }) {
                                        Text("MoFA नियोग पृष्ठ खोल्नुहोस्")
                                    }
                                }
                            }
                        }
                    }
                }
                5 -> { // ठगी सावधानी
                    val alerts = activePathway?.scamAlertsNp ?: listOf(
                        "भिजिट भिसामा काम गर्न पठाउने कुनै पनि प्रस्ताव अस्वीकार गर्नुहोस्।",
                        "आधिकारिक सरकारी पोर्टलमा आफैँ भिसा नजाँची पैसा नदिनुहोस्।"
                    )
                    alerts.forEach { alert ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = BideshColors.CrimsonAlert.copy(alpha = 0.09f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("सावधानी चेतावनी", color = BideshColors.CrimsonAlert, fontWeight = FontWeight.Bold)
                                Text(alert)
                                OutlinedButton(onClick = { onSpeak(alert) }) {
                                    Text("आवाजमा सुन्नुहोस्")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
