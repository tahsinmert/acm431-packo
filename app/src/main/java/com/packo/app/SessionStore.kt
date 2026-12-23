package com.packo.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/*
 * ÜYE 1 — Oturum yönetimi
 *
 * Token'ı telefonda şifreli saklar; ekran dönünce veya uygulama kapanınca
 * tekrar giriş gerekmez. Şifreleme anahtarı Android Keystore'da durur, yani
 * uygulama dosyaları kopyalansa bile token okunamaz. Parola hiç saklanmaz.
 */
internal data class Session(val token: String, val studentNumber: String, val refresh: String = "")

internal class SessionStore(private val context: Context) {
    private val preferences by lazy {
        context.getSharedPreferences("session", Context.MODE_PRIVATE)
    }
    private val cipher = SessionCipher(::key)

    fun load(): Session? = try {
        preferences.getString(KEY_SESSION, null)
            ?.let { cipher.decrypt(it) }
            ?.let { JSONObject(it) }
            ?.let { Session(it.getString("token"), it.getString("studentNumber"), it.optString("refresh")) }
    } catch (e: Exception) {
        null
    }

    // Kaydedilemezse oturum yine açık kalır, sadece uygulama kapanınca kaybolur.
    fun save(session: Session) {
        try {
            val json = JSONObject()
                .put("token", session.token)
                .put("studentNumber", session.studentNumber)
                .put("refresh", session.refresh)
            preferences.edit()
                .putString(KEY_SESSION, cipher.encrypt(json.toString()))
                .apply()
        } catch (e: Exception) {
            clear()
        }
    }

    fun clear() {
        preferences.edit().remove(KEY_SESSION).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "packo_session"
        const val KEY_SESSION = "session"
    }
}
