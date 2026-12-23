package com.automaforge.android.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.automaforge.android.core.*
import com.automaforge.android.data.ai.*
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * User-supplied secret encrypted with a non-exportable Android Keystore key. Never embedded in the
 * APK.
 */
class ApiKeyStore(context: Context) {
    private val settings = AiSettings(context)
    private val prefs = context.getSharedPreferences("private_settings", 0)

    private fun key(provider: AiProvider): SecretKey {
        val alias = "automaforge-" + provider.id
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey(alias, null) as? SecretKey)
            ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply {
                    init(
                        KeyGenParameterSpec.Builder(
                                alias,
                                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                            )
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build()
                    )
                }
                .generateKey()
    }

    @Synchronized
    fun save(value: String) = saveFor(settings.provider(), value)

    @Synchronized
    fun saveFor(provider: AiProvider, value: String) {
        val prefix = if (provider == AiProvider.OPENAI) "api_key" else "nvidia_api_key"
        if (value.isBlank()) {
            clearFor(provider)
            return
        }
        val cipher =
            Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(provider)) }
        val encoded =
            Base64.encodeToString(cipher.doFinal(value.trim().toByteArray()), Base64.NO_WRAP)
        check(
            prefs
                .edit()
                .putString(prefix + "_encrypted", encoded)
                .putString(prefix + "_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .remove(prefix)
                .commit()
        )
    }

    @Synchronized
    fun read(): String = readFor(settings.provider())

    @Synchronized
    fun readFor(provider: AiProvider): String {
        val prefix = if (provider == AiProvider.OPENAI) "api_key" else "nvidia_api_key"
        synchronized(ApiKeyStore::class.java) {
            val legacy = prefs.getString(prefix, "").orEmpty()
            if (legacy.isNotEmpty()) saveFor(provider, legacy)
            val encoded = prefs.getString(prefix + "_encrypted", null) ?: return ""
            val iv = Base64.decode(prefs.getString(prefix + "_iv", "").orEmpty(), Base64.NO_WRAP)
            return Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, key(provider), GCMParameterSpec(128, iv))
                String(doFinal(Base64.decode(encoded, Base64.NO_WRAP)), Charsets.UTF_8)
            }
        }
    }

    fun clear() = clearFor(settings.provider())

    @Synchronized
    fun clearFor(provider: AiProvider) {
        val prefix = if (provider == AiProvider.OPENAI) "api_key" else "nvidia_api_key"
        check(prefs.edit().remove(prefix).remove(prefix + "_encrypted").remove(prefix + "_iv").commit())
    }
}
