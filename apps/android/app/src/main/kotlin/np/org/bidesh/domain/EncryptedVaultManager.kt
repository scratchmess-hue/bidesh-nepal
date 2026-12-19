package np.org.bidesh.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object EncryptedVaultManager {
    private const val KEY_ALIAS = "bidesh_vault_aes256"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        ks.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return keyGen.generateKey()
    }

    fun encryptToVault(context: Context, filename: String, plainBytes: ByteArray): File {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainBytes)

        val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
        val out = File(vaultDir, "$filename.enc")
        out.outputStream().use { os ->
            os.write(iv.size)
            os.write(iv)
            os.write(encrypted)
        }
        return out
    }

    fun decryptFromVault(encFile: File): ByteArray {
        val all = encFile.readBytes()
        val ivLen = all[0].toInt() and 0xFF
        val iv = all.copyOfRange(1, 1 + ivLen)
        val ciphertext = all.copyOfRange(1 + ivLen, all.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    fun listVaultFiles(context: Context): List<File> {
        val vaultDir = File(context.filesDir, "vault")
        return vaultDir.listFiles()?.filter { it.name.endsWith(".enc") }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun panicWipeVault(context: Context) {
        File(context.filesDir, "vault").deleteRecursively()
        File(context.filesDir, "exports").deleteRecursively()
    }

    /**
     * Applies a diagonal translucent anti-misuse watermark across a document bitmap.
     */
    fun applyAntiMisuseWatermark(source: Bitmap, purposeAgency: String, dateIso: String): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val text = "केवल $purposeAgency भिसा आवेदनको प्रयोजनका लागि मात्र — मिति: $dateIso"

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 180, 20, 35)
            textSize = maxOf(22f, result.width / 26f)
            isFakeBoldText = true
        }

        canvas.save()
        canvas.rotate(-32f, result.width / 2f, result.height / 2f)
        val stepY = paint.textSize * 4.2f
        var y = -result.height * 0.4f
        while (y < result.height * 1.5f) {
            canvas.drawText(text, -result.width * 0.25f, y, paint)
            y += stepY
        }
        canvas.restore()
        return result
    }

    fun exportPasswordEncryptedBackup(context: Context, password: String, payloadJson: ByteArray): File {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 65536, 256)
        val key = SecretKeySpec(factory.generateSecret(spec).encoded, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val enc = cipher.doFinal(payloadJson)

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val out = File(exportsDir, "bidesh_backup_${System.currentTimeMillis()}.bideshbackup")
        out.outputStream().use { os ->
            os.write("BDSH1".toByteArray())
            os.write(salt)
            os.write(iv.size)
            os.write(iv)
            os.write(enc)
        }
        return out
    }
}
