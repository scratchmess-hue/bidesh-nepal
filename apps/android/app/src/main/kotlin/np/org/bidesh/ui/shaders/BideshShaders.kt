package np.org.bidesh.ui.shaders

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import np.org.bidesh.ui.theme.BideshColors

/**
 * AGSL RuntimeShader effects (API 33+) with automatic crisp gradient fallback for low-GPU / battery-saver mode.
 */
object BideshShaders {
    private const val PASSPORT_GOLD_FOIL_AGSL = """
        uniform float2 uSize;
        uniform float uTime;
        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
            float wave = sin(uv.x * 16.0 + uv.y * 8.0 + uTime * 1.4) * 0.5 + 0.5;
            float guilloche = sin(uv.x * 48.0 - uv.y * 32.0) * 0.04;
            half3 maroon = half3(0.431, 0.078, 0.137);
            half3 gold = half3(0.831, 0.686, 0.216);
            float sheen = smoothstep(0.35, 0.95, wave) * 0.28 + guilloche;
            half3 col = mix(maroon, gold, clamp(sheen, 0.0, 0.45));
            return half4(col, 1.0);
        }
    """

    private const val FORENSIC_SCANNER_AGSL = """
        uniform float2 uSize;
        uniform float uTime;
        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(uSize, float2(1.0, 1.0));
            float beamY = fract(uTime * 0.35);
            float dist = abs(uv.y - beamY);
            float beam = exp(-dist * 38.0);
            half3 base = half3(0.059, 0.090, 0.165);
            half3 emerald = half3(0.063, 0.725, 0.506);
            half3 col = mix(base, emerald, beam * 0.65);
            return half4(col, 1.0);
        }
    """

    fun passportCardBrush(width: Float, height: Float, timeSec: Float, enableShaders: Boolean): Brush {
        if (enableShaders && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && width > 1f && height > 1f) {
            return try {
                val shader = RuntimeShader(PASSPORT_GOLD_FOIL_AGSL)
                shader.setFloatUniform("uSize", width, height)
                shader.setFloatUniform("uTime", timeSec)
                ShaderBrush(shader)
            } catch (_: Throwable) {
                fallbackPassportBrush()
            }
        }
        return fallbackPassportBrush()
    }

    fun forensicScannerBrush(width: Float, height: Float, timeSec: Float, enableShaders: Boolean): Brush {
        if (enableShaders && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && width > 1f && height > 1f) {
            return try {
                val shader = RuntimeShader(FORENSIC_SCANNER_AGSL)
                shader.setFloatUniform("uSize", width, height)
                shader.setFloatUniform("uTime", timeSec)
                ShaderBrush(shader)
            } catch (_: Throwable) {
                Brush.verticalGradient(listOf(BideshColors.HimalayanSlate, Color(0xFF0B3B2E), BideshColors.HimalayanSlate))
            }
        }
        return Brush.verticalGradient(listOf(BideshColors.HimalayanSlate, Color(0xFF0B3B2E), BideshColors.HimalayanSlate))
    }

    private fun fallbackPassportBrush(): Brush = Brush.linearGradient(
        colors = listOf(BideshColors.PassportMaroonDark, BideshColors.PassportMaroon, Color(0xFF8A2232))
    )
}
