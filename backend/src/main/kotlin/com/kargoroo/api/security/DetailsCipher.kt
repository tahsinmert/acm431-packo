package com.kargoroo.api.security

import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class DetailsCipher(key: ByteArray) {
    init { require(key.size == 32) }

    private val secret = SecretKeySpec(key.copyOf(), "AES")
    private val random = SecureRandom()

    fun encrypt(matchId: UUID, field: String, value: String): ByteArray {
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, nonce, matchId, field)
        return nonce + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
    }

    fun decrypt(matchId: UUID, field: String, stored: ByteArray): String {
        require(stored.size >= 28)
        val cipher = cipher(
            Cipher.DECRYPT_MODE,
            stored.copyOfRange(0, 12),
            matchId,
            field
        )
        return cipher.doFinal(
            stored.copyOfRange(12, stored.size)
        ).toString(Charsets.UTF_8)
    }

    private fun cipher(
        mode: Int,
        nonce: ByteArray,
        matchId: UUID,
        field: String
    ): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, secret, GCMParameterSpec(128, nonce))
            updateAAD(
                "pickup-details:$matchId:$field"
                    .toByteArray(Charsets.UTF_8)
            )
        }
}
