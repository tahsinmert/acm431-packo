package com.kargoroo.api

import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.db.DevData
import com.kargoroo.api.security.LoginThrottle
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// ÜYE 1 — Giriş denemesi sınırının testleri.
class LoginLimitTest {
    private suspend fun HttpClient.login(number: String, password: String): HttpResponse =
        post("/dev/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"studentNumber":"$number","password":"$password"}""")
        }

    private fun app(block: suspend HttpClient.() -> Unit) = testApplication {
        val ds = TestDatabase.fresh()
        application { module(AppConfig.forTests(), ds) }
        client.block()
    }

    @Test
    fun `sixth wrong password is blocked, even the right one`() = app {
        repeat(5) { assertEquals(HttpStatusCode.Unauthorized, login("20260001", "wrong").status) }

        val blocked = login("20260001", DevData.PASSWORD)

        assertEquals(HttpStatusCode.TooManyRequests, blocked.status)
        assertTrue(blocked.bodyAsText().contains("TOO_MANY_ATTEMPTS"))
        assertNotNull(blocked.headers[HttpHeaders.RetryAfter])
        // Başka öğrenci etkilenmez.
        assertEquals(HttpStatusCode.OK, login("20260002", DevData.PASSWORD).status)
    }

    @Test
    fun `successful login resets the counter`() = app {
        repeat(2) {
            repeat(4) { login("20260001", "wrong") }
            assertEquals(HttpStatusCode.OK, login("20260001", DevData.PASSWORD).status)
        }
    }

    @Test
    fun `block ends after the window`() {
        var time = Instant.parse("2026-01-01T00:00:00Z")
        val throttle = LoginThrottle(maxAttempts = 2, now = { time })

        repeat(2) { assertNull(throttle.tryAcquire("a")) }
        assertEquals(900, throttle.tryAcquire("a"))

        time = time.plus(Duration.ofMinutes(15))
        assertNull(throttle.tryAcquire("a"))
    }
}
