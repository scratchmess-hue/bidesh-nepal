package np.org.bidesh.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import np.org.bidesh.data.CountryInfo
import np.org.bidesh.data.PackVerificationState
import np.org.bidesh.domain.BikramSambatCalendar
import np.org.bidesh.ui.components.OfflineGlobe3D
import np.org.bidesh.ui.shaders.BideshShaders
import np.org.bidesh.ui.theme.BideshColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeGlobeScreen(
    topCorridors: List<CountryInfo>,
    verificationState: PackVerificationState,
    showEnglishTerms: Boolean,
    enableShaders: Boolean,
    devanagariDigits: Boolean,
    onSelectCountry: (CountryInfo) -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val todayAd = remember { BikramSambatCalendar.todayKathmanduAd() }
    val todayBs = remember(todayAd) { BikramSambatCalendar.adToBs(todayAd) }

    val pathwayFilters = listOf(
        "वैदेशिक रोजगारी" to "Work",
        "विद्यार्थी भिसा" to "Student",
        "भ्रमण / टुरिस्ट" to "Visit",
        "आश्रित / परिवार" to "Dependent",
        "सीप / PR" to "Skilled/PR",
        "मौसमी / G2G" to "G2G/Seasonal"
    )
    var selectedPathway by remember { mutableStateOf("वैदेशिक रोजगारी") }

    val shimmer = rememberInfiniteTransition(label = "foil")
    val timeSec by shimmer.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "foilTime"
    )
    var cardSize by remember { mutableStateOf(IntSize(600, 220)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Passport Gold Foil Journey Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .onSizeChanged { cardSize = it }
                .background(
                    BideshShaders.passportCardBrush(
                        cardSize.width.toFloat(),
                        cardSize.height.toFloat(),
                        timeSec,
                        enableShaders
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "विदेश (BIDESH) • राहदानी यात्रा कार्ड",
                        color = BideshColors.SoftGold,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = if (verificationState.signatureVerified) BideshColors.EmeraldVerified else BideshColors.AmberCaution,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (verificationState.signatureVerified) "Ed25519 प्रमाणित ✓" else "जाँच गर्नुहोस्",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "नेपाल समय (UTC+05:45) • वि.सं. ${todayBs?.formatNp(devanagariDigits) ?: "२०८३"} (${todayBs?.monthNameNp() ?: ""})",
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "${verificationState.countriesCount} देश • १००% अफलाइन निर्देशिका, ठगी जाँच र SOP स्टुडियो",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSpeak("विदेश एपमा स्वागत छ। यहाँबाट तपाईं १९५ देशको आधिकारिक भिसा प्रक्रिया, कानुनी लागत र ठगी जाँच १०० प्रतिशत अफलाइन हेर्न सक्नुहुन्छ।")
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BideshColors.SoftGold)
                    ) {
                        Text("आवाज सहायता सुन्नुहोस्")
                    }
                }
            }
        }

        // Offline 3D Globe
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = BideshColors.HimalayanSlate)
        ) {
            OfflineGlobe3D(topCorridors = topCorridors, enableFancyShaders = enableShaders)
        }

        // 1-Tap Pathway Filter Pills
        Text("यात्राको उद्देश्य छान्नुहोस्", style = MaterialTheme.typography.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            pathwayFilters.forEach { (npLabel, enLabel) ->
                val label = if (showEnglishTerms) "$npLabel ($enLabel)" else npLabel
                FilterChip(
                    selected = selectedPathway == npLabel,
                    onClick = { selectedPathway = npLabel },
                    label = { Text(label) }
                )
            }
        }

        // Quick Launch Fraud Alert & DoFE 34001 SMS Check
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onNavigateToTab(2) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = BideshColors.CrimsonAlert)
            ) {
                Text("ठगी जाँच स्क्यानर")
            }
            Button(
                onClick = {
                    val uri = Uri.parse("smsto:34001")
                    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                        putExtra("sms_body", "LT ")
                    }
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = BideshColors.PassportMaroon)
            ) {
                Text("DoFE ३४००१ SMS")
            }
        }

        // Top Nepali Corridors Horizontal Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("प्रमुख नेपाली गन्तव्यहरू", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "सबै १९५ देश ->",
                color = BideshColors.PassportMaroon,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onNavigateToTab(1) }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            topCorridors.take(6).forEach { c ->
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
                                text = "${c.continentNp} • मुद्रा: ${c.currencyCode}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = BideshColors.PassportMaroon.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = c.iso2,
                                color = BideshColors.PassportMaroon,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Non-Affiliation Disclaimer Banner
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "गैर-सरकारी घोषणा: विदेश (BIDESH) स्वतन्त्र नागरिक सचेतना प्लेटफर्म हो। यो नेपाल सरकार वा कुनै विदेशी दूतावाससँग आबद्ध छैन।",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
