package com.kargoroo.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket
import kotlin.concurrent.thread

// ÜYE 1 — API istemcisinin testleri. Gerçek sunucu yerine tek istek cevaplayan küçük bir soket.
@OptIn(ExperimentalCoroutinesApi::class)
class ApiClientTest {
    private val server = ServerSocket(0)
    private val received = StringBuilder()
    private var serverThread: Thread? = null

    // "/" ile biten adres de düzgün çalışmalı.
    private val url = "http://127.0.0.1:${server.localPort}/"

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() {
        server.close()
        Dispatchers.resetMain()
    }

    private fun answer(status: String, body: String) {
        serverThread = thread {
            server.accept().use { socket ->
                val input = socket.getInputStream().bufferedReader()
                var length = 0
                while (true) {
                    val line = input.readLine()
                    if (line.isNullOrEmpty()) break
                    received.appendLine(line)
                    if (line.startsWith("Content-Length:", ignoreCase = true)) {
                        length = line.substringAfter(':').trim().toInt()
                    }
                }
                repeat(length) { received.append(input.read().toChar()) }
                socket.getOutputStream().write(
                    ("HTTP/1.1 $status\r\nContent-Length: ${body.toByteArray().size}\r\n" +
                        "Connection: close\r\n\r\n$body").toByteArray()
                )
            }
        }
    }

    @Test
    fun sendsTokenKeyAndBody() = runBlocking {
        answer("201 Created", """{"ok":true}""")

        val result = ApiClient(url).request(
            "POST", "/v1/pickup-requests", "abc",
            JSONObject().put("carrierId", "c1"), "key-1"
        )
        serverThread?.join()

        assertEquals("""{"ok":true}""", result)
        assertTrue(received.startsWith("POST /v1/pickup-requests HTTP/1.1"))
        assertTrue(received.contains("Authorization: Bearer abc"))
        assertTrue(received.contains("Idempotency-Key: key-1"))
        assertTrue(received.contains("""{"carrierId":"c1"}"""))
    }

    @Test
    fun expiredTokenIsReported() = runBlocking {
        answer("401 Unauthorized", """{"code":"UNAUTHORIZED","requestId":"req_1"}""")
        var expired: String? = null

        val error = runCatching {
            ApiClient(url) { expired = it }.request("GET", "/v1/carriers", "old")
        }.exceptionOrNull() as PackoApiException

        assertEquals("old", expired)
        assertEquals("UNAUTHORIZED", error.code)
    }

    @Test
    fun wrongPasswordIsNotAnExpiredSession() = runBlocking {
        answer("401 Unauthorized", "{}")
        var expired: String? = null

        runCatching { ApiClient(url) { expired = it }.request("POST", "/dev/login") }

        assertEquals(null, expired)
    }
}
