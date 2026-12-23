package com.kargoroo.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.SocketTimeoutException

// ÜYE 1 — Hata mesajlarının testleri. Telefon ya da sunucu gerekmez.
class PackoErrorsTest {
    @Test
    fun readsCodeAndRequestIdFromBody() {
        val error = parseApiError(409, """{"code":"CARRIER_UNAVAILABLE","requestId":"req_1"}""")
        assertEquals("CARRIER_UNAVAILABLE", error.code)
        assertEquals("req_1", error.requestId)
    }

    @Test
    fun survivesBodyThatIsNotJson() {
        assertNull(parseApiError(502, "<html>Bad gateway</html>").code)
        assertNull(parseApiError(500, null).code)
    }

    @Test
    fun wrongPasswordAndNoConnectionAreDifferent() {
        assertEquals(
            "Wrong student number or password.",
            loginErrorMessage(parseApiError(401, """{"code":"UNAUTHORIZED"}"""))
        )
        assertEquals(
            "Can't reach the server. Check your internet connection.",
            loginErrorMessage(SocketTimeoutException())
        )
    }

    @Test
    fun tooManyAttemptsAsksToWait() {
        assertEquals(
            "Too many attempts. Please wait 15 minutes.",
            loginErrorMessage(parseApiError(429, """{"code":"TOO_MANY_ATTEMPTS"}"""))
        )
    }

    @Test
    fun serverErrorShowsReference() {
        val error = parseApiError(500, """{"code":"INTERNAL_ERROR","requestId":"req_9"}""")
        assertEquals("Server error. Please try again. (Ref: req_9)", errorMessage(error, "x"))
    }

    @Test
    fun unknownProblemUsesFallback() {
        assertEquals("x", errorMessage(IllegalStateException(), "x"))
        assertEquals("x", errorMessage(parseApiError(418, null), "x"))
    }
}
