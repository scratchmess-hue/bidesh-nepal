package np.org.bidesh

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.fragment.app.FragmentActivity
import np.org.bidesh.data.CountryInfo
import np.org.bidesh.data.PackRepository
import np.org.bidesh.ui.components.NepaliTtsHelper
import np.org.bidesh.ui.screens.CostAndSopScreen
import np.org.bidesh.ui.screens.CountryExplorerScreen
import np.org.bidesh.ui.screens.HomeGlobeScreen
import np.org.bidesh.ui.screens.RedFlagScannerScreen
import np.org.bidesh.ui.screens.VaultSosSettingsScreen
import np.org.bidesh.ui.theme.AppThemeMode
import np.org.bidesh.ui.theme.BideshColors
import np.org.bidesh.ui.theme.BideshTheme
import np.org.bidesh.ui.theme.loadDevanagariFontFamily

class MainActivity : FragmentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repo = PackRepository(this)
        runCatching { repo.initialize() }
        val devanagariFont = loadDevanagariFontFamily(this)

        setContent {
            val tts = remember { NepaliTtsHelper(this) }
            DisposableEffect(Unit) {
                onDispose { tts.shutdown() }
            }

            var themeMode by remember { mutableStateOf(AppThemeMode.PASSPORT_DAYLIGHT) }
            var showEnglishTerms by remember { mutableStateOf(true) }
            var devanagariDigits by remember { mutableStateOf(true) }
            var enableShaders by remember { mutableStateOf(true) }
            var fontScale by remember { mutableFloatStateOf(1.0f) }
            var ttsEnabled by remember { mutableStateOf(true) }
            var ttsRate by remember { mutableFloatStateOf(0.95f) }

            tts.enabled = ttsEnabled
            tts.speechRate = ttsRate

            var currentTab by remember { mutableIntStateOf(0) }
            var selectedCountry by remember { mutableStateOf<CountryInfo?>(null) }
            val topCorridors = remember { repo.getAllCountries().filter { it.isTopCorridor } }

            val navItems = listOf(
                "गृह" to "🏠",
                "देश र भिसा" to "🌍",
                "ठगी जाँच" to "🛡️",
                "खर्च र SOP" to "🧮",
                "भल्ट र सेटिङ" to "🔐"
            )

            BideshTheme(themeMode = themeMode, fontScale = fontScale, fontFamily = devanagariFont) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "विदेश (BIDESH)",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = BideshColors.PassportMaroon
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            navItems.forEachIndexed { idx, (label, icon) ->
                                NavigationBarItem(
                                    selected = currentTab == idx,
                                    onClick = {
                                        currentTab = idx
                                        if (idx != 1) selectedCountry = null
                                    },
                                    icon = { Text(icon) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (currentTab) {
                            0 -> HomeGlobeScreen(
                                topCorridors = topCorridors,
                                verificationState = repo.verificationState,
                                showEnglishTerms = showEnglishTerms,
                                enableShaders = enableShaders,
                                devanagariDigits = devanagariDigits,
                                onSelectCountry = {
                                    selectedCountry = it
                                    currentTab = 1
                                },
                                onNavigateToTab = { currentTab = it },
                                onSpeak = { tts.speak(it) }
                            )
                            1 -> CountryExplorerScreen(
                                repo = repo,
                                selectedCountry = selectedCountry,
                                showEnglishTerms = showEnglishTerms,
                                devanagariDigits = devanagariDigits,
                                onSelectCountry = { selectedCountry = it },
                                onOpenCalculatorForCountry = {
                                    selectedCountry = it
                                    currentTab = 3
                                },
                                onSpeak = { tts.speak(it) }
                            )
                            2 -> RedFlagScannerScreen(
                                repo = repo,
                                enableShaders = enableShaders,
                                onSpeak = { tts.speak(it) }
                            )
                            3 -> CostAndSopScreen(
                                repo = repo,
                                preselectedCountry = selectedCountry,
                                devanagariDigits = devanagariDigits,
                                onSpeak = { tts.speak(it) }
                            )
                            else -> VaultSosSettingsScreen(
                                repo = repo,
                                themeMode = themeMode,
                                onThemeChange = { themeMode = it },
                                showEnglishTerms = showEnglishTerms,
                                onShowEnglishTermsChange = { showEnglishTerms = it },
                                devanagariDigits = devanagariDigits,
                                onDevanagariDigitsChange = { devanagariDigits = it },
                                enableShaders = enableShaders,
                                onEnableShadersChange = { enableShaders = it },
                                fontScale = fontScale,
                                onFontScaleChange = { fontScale = it },
                                ttsEnabled = ttsEnabled,
                                onTtsEnabledChange = { ttsEnabled = it },
                                ttsRate = ttsRate,
                                onTtsRateChange = { ttsRate = it }
                            )
                        }
                    }
                }
            }
        }
    }
}
