package org.openext.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface TokenVault { fun read(id: String): String; fun put(id: String, token: String); fun remove(id: String) }
class SecretVault(context: Context) : TokenVault {
    private val prefs = context.getSharedPreferences("encrypted_tokens", Context.MODE_PRIVATE)
    override fun read(id: String): String {
        val encoded = prefs.getString(id, null) ?: return ""
        return try {
            val parts = encoded.split(':', limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) { throw AppFailure("err_token") }
    }
    override fun put(id: String, token: String) {
        if (token.isEmpty()) { remove(id); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key())
        val value = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cipher.doFinal(token.toByteArray()), Base64.NO_WRAP)
        if (!prefs.edit().putString(id, value).commit()) throw AppFailure("err_save")
    }
    override fun remove(id: String) { prefs.edit().remove(id).commit() }
    private fun key(): SecretKey = synchronized(KEY) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY, null) as? SecretKey)?.let { return@synchronized it }
        KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private companion object { const val KEY = "openext_source_token_v1" }
}
