package com.kargoroo.api

import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.security.DetailsCipher
import org.junit.jupiter.api.Test
import java.util.UUID
import javax.crypto.AEADBadTagException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DetailsCipherTest {
    @Test
    fun ciphertextIsRandomizedAndAuthenticated() {
        val cipher = DetailsCipher(AppConfig.forTests().pickupDetailsKey)
        val id = UUID.randomUUID()

        val first = cipher.encrypt(id, "tracking", "DEMO")
        val second = cipher.encrypt(id, "tracking", "DEMO")

        assertFalse(first.contentEquals(second))
        assertEquals("DEMO", cipher.decrypt(id, "tracking", first))

        assertFailsWith<AEADBadTagException> {
            cipher.decrypt(id, "pickup", first)
        }

        first[first.lastIndex] = (first.last().toInt() xor 1).toByte()

        assertFailsWith<AEADBadTagException> {
            cipher.decrypt(id, "tracking", first)
        }
    }
}
