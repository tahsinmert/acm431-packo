package com.kargoroo.api

import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.db.DevData
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.*

class IdempotencyCleanupTest {

    @Test
    fun scheduledCleanupRemovesOnlyExpiredKeys() {
        val ds = TestDatabase.fresh()

        testApplication {
            application {
                module(
                    AppConfig.forTests().copy(
                        idempotencyCleanupIntervalSeconds = 1
                    ),
                    ds
                )
            }

            val login = client.post("/dev/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"studentNumber":"20260001","password":"${DevData.PASSWORD}"}""")
            }

            assertEquals(HttpStatusCode.OK, login.status)
            val token = Json.parseToJsonElement(login.bodyAsText())
                .jsonObject["accessToken"]!!.jsonPrimitive.content

            suspend fun create(key: String): String {
                val response = client.post("/v1/pickup-requests") {
                    header(HttpHeaders.Authorization, "Bearer $token")
                    header("Idempotency-Key", key)
                    contentType(ContentType.Application.Json)
                    setBody("""{"carrierId":"${DevData.carrierA}"}""")
                }
                assertEquals(HttpStatusCode.Created, response.status)
                return Json.parseToJsonElement(response.bodyAsText())
                    .jsonObject["requestId"]!!.jsonPrimitive.content
            }

            val expiredKey = UUID.randomUUID().toString()
            val activeKey = UUID.randomUUID().toString()

            val expiredRequest = create(expiredKey)
            val activeRequest = create(activeKey)

            assertEquals(2L, ds.count("SELECT count(*) FROM idempotency_keys"))

            ds.connection.use { c ->
                c.prepareStatement(
                    "UPDATE idempotency_keys SET expires_at = now() - interval '1 hour' WHERE key = ?"
                ).use { stmt ->
                    stmt.setObject(1, UUID.fromString(expiredKey))
                    assertEquals(1, stmt.executeUpdate())
                }
            }

            withContext(Dispatchers.IO) {
                withTimeout(10000L) {
                    while (ds.count(
                        "SELECT count(*) FROM idempotency_keys"
                    ) != 1L) {
                        delay(100)
                    }
                }
            }

            assertEquals(2L, ds.count("SELECT count(*) FROM pickup_requests"))

            // A valid key must still replay the original request.
            assertEquals(activeRequest, create(activeKey))

            // An expired key may be reused after its retention period.
            assertNotEquals(expiredRequest, create(expiredKey))
            assertEquals(3L, ds.count("SELECT count(*) FROM pickup_requests"))
        }
    }
}
