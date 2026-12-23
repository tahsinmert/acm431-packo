package com.kargoroo.app

import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/*
 * ÜYE 1 — Oturumu şifreleme (AES-GCM)
 *
 * GCM hem gizler hem de değiştirilmiş veriyi fark eder. Android'e özel bir şey
 * kullanmadığı için normal bir birim testiyle deneyebiliyoruz.
 */
internal class SessionCipher(private val key: () -> SecretKey) {

    // Çıktı: hex(IV + şifreli veri). IV'yi her seferinde Cipher kendisi üretir.
    fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val bytes = cipher.iv + cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    // Bozuk veri veya yanlış anahtar durumunda null döner, uygulama çökmez.
    fun decrypt(hex: String): String? = try {
        val bytes = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE, key(),
            GCMParameterSpec(128, bytes, 0, IV_BYTES)
        )
        String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}
