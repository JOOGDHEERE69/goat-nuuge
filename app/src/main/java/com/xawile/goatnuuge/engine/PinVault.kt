package com.xawile.goatnuuge.engine

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The eDahab PIN, AES-256-GCM encrypted with a non-exportable Android
 * Keystore key; prefs hold only base64(iv || ciphertext). The PIN never goes
 * to Supabase, the log, a notification or plain preferences, and the UI can
 * only ask whether one is saved ([hasPin]) — never read it back.
 *
 * [seal]/[open] also protect the sign-in session tokens at rest.
 */
object PinVault {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "goatnuuge_pin_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val PREFS = "goat_vault"
    private const val KEY_PIN = "pin_enc"

    /** What a PIN read off the screen becomes. */
    const val MASK = "••••"

    @Volatile private var cachedPattern: Regex? = null
    @Volatile private var patternBuilt = false

    fun hasPin(context: Context): Boolean = prefs(context).contains(KEY_PIN) && readPin(context).isNotEmpty()

    fun savePin(context: Context, pin: String) {
        prefs(context).edit().putString(KEY_PIN, seal(pin)).apply()
        patternBuilt = false
    }

    /** Only the engine calls this, right before typing into a verified prompt. */
    fun readPin(context: Context): String {
        val stored = prefs(context).getString(KEY_PIN, null) ?: return ""
        return try {
            open(stored)
        } catch (e: Exception) {
            LogWriter.error(context, "security", "PIN could not be read (${e.javaClass.simpleName}); set it again")
            ""
        }
    }

    /** [text] with the saved PIN blanked out wherever it stands as a whole number. */
    fun scrub(context: Context, text: String): String {
        if (!patternBuilt) {
            val pin = readPin(context)
            cachedPattern = if (pin.length >= 3) Regex("(?<!\\d)${Regex.escape(pin)}(?!\\d)") else null
            patternBuilt = true
        }
        return cachedPattern?.replace(text, MASK) ?: text
    }

    fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    fun open(stored: String): String {
        val sealed = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        return String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES), Charsets.UTF_8)
    }

    @Synchronized
    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
