package com.kargoroo.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

// ÜYE 1 — Oturum şifrelemesinin testleri. Gerçek Keystore yerine test anahtarı kullanılır.
class SessionCipherTest {
    private fun newKey(): SecretKey =
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    private val key = newKey()
    private val cipher = SessionCipher { key }

    @Test
    fun readsBackWhatItWrote() {
        assertEquals("token-123", cipher.decrypt(cipher.encrypt("token-123")))
    }

    @Test
    fun storedTextDoesNotContainTheToken() {
        val hex = "token-123".toByteArray().joinToString("") { "%02x".format(it) }
        assertFalse(cipher.encrypt("token-123").contains(hex))
    }

    @Test
    fun changedOrForeignDataIsRejected() {
        val stored = cipher.encrypt("token-123")
        val last = if (stored.last() == '0') '1' else '0'

        assertNull(cipher.decrypt(stored.dropLast(1) + last))
        assertNull(cipher.decrypt("not-hex"))
        assertNull(cipher.decrypt(""))
        val other = newKey()
        assertNull(SessionCipher { other }.decrypt(stored))
    }
}
