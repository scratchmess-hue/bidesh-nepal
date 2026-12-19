package np.org.bidesh.ui.components

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class NepaliTtsHelper(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    var speechRate: Float = 0.95f
    var enabled: Boolean = true

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale("ne", "NP"))
                ready = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                if (!ready) {
                    // Fallback to Hindi/Devanagari phonetics if ne-NP voice pack isn't downloaded
                    tts?.setLanguage(Locale("hi", "IN"))
                    ready = true
                }
            }
        }
    }

    fun speak(text: String) {
        if (!enabled || !ready) return
        tts?.setSpeechRate(speechRate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bidesh_tts")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}
