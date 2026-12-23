package com.kargoroo.api

import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.db.DevData
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Test
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.*

class PickupDetailsFlowTest {

    private fun app(
        block: suspend ApplicationTestBuilder.(DataSource) -> Unit
    ) {
        val ds = TestDatabase.fresh()
        testApplication {
            application { module(AppConfig.forTests(), ds) }
            block(ds)
        }
    }

    private suspend fun HttpResponse.field(name: String): String =
        Json.parseToJsonElement(bodyAsText())
            .jsonObject[name]!!.jsonPrimitive.content

    private suspend fun HttpClient.login(number: String): String {
        val response = post("/dev/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"studentNumber":"$number","password":"${DevData.PASSWORD}"}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        return response.field("accessToken")
    }

    private suspend fun HttpClient.create(
        path: String, token: String
    ): HttpResponse = post(path) {
        header(HttpHeaders.Authorization, "Bearer $token")
        header("Idempotency-Key", UUID.randomUUID().toString())
        contentType(ContentType.Application.Json)
        setBody("""{"carrierId":"${DevData.carrierA}"}""")
    }

    private suspend fun HttpClient.read(
        path: String, token: String?
    ): HttpResponse = get(path) {
        token?.let {
            header(HttpHeaders.Authorization, "Bearer $it")
        }
    }

    private suspend fun HttpClient.write(
        path: String, token: String?, body: String
    ): HttpResponse = put(path) {
        token?.let {
            header(HttpHeaders.Authorization, "Bearer $it")
        }
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private data class Fixture(
        val requester: String,
        val helper: String,
        val outsider: String,
        val matchId: String
    ) {
        val path get() = "/v1/matches/$matchId/pickup-details"
    }

    private suspend fun HttpClient.fixture(): Fixture {
        val a = login("20260001")
        val b = login("20260002")
        val c = login("20260003")

        val request = create("/v1/pickup-requests", a)
        assertEquals(HttpStatusCode.Created, request.status)
        val requestId = request.field("requestId")

        val offer = create("/v1/help-offers", b)
        assertEquals(HttpStatusCode.Created, offer.status)

        val matchId = read("/v1/pickup-requests/$requestId", a)
            .field("matchId")

        return Fixture(a, b, c, matchId)
    }

    private val details =
        """{"trackingCode":"TEST-98765","pickupCode":"1234","notes":"Demo package"}"""

    @Test
    fun participantAuthorizationAndUpdate() = app { ds ->
        val f = client.fixture()

        assertEquals(HttpStatusCode.NotFound,
            client.read(f.path, f.requester).status)
        assertEquals(HttpStatusCode.Unauthorized,
            client.read(f.path, null).status)
        assertEquals(HttpStatusCode.Unauthorized,
            client.write(f.path, null, details).status)

        assertEquals(HttpStatusCode.NotFound,
            client.write(f.path, f.helper, details).status)
        assertEquals(HttpStatusCode.NotFound,
            client.write(f.path, f.outsider, details).status)

        val saved = client.write(f.path, f.requester, details)
        assertEquals(HttpStatusCode.OK, saved.status)
        assertEquals("no-store", saved.headers[HttpHeaders.CacheControl])

        for (token in listOf(f.requester, f.helper)) {
            val response = client.read(f.path, token)
            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("no-store", response.headers[HttpHeaders.CacheControl])
            assertEquals("TEST-98765", response.field("trackingCode"))
            assertEquals("1234", response.field("pickupCode"))
            assertEquals("Demo package", response.field("notes"))
        }

        assertEquals(HttpStatusCode.NotFound,
            client.read(f.path, f.outsider).status)

        val updated = details.replace("Demo package", "Updated package")
        assertEquals(HttpStatusCode.OK,
            client.write(f.path, f.requester, updated).status)
        assertEquals("Updated package",
            client.read(f.path, f.helper).field("notes"))

        assertEquals(1L, ds.count("SELECT count(*) FROM pickup_details"))
    }

    @Test
    fun invalidDetailsAreRejected() = app { ds ->
        val f = client.fixture()

        val invalidBodies = listOf(
            """{"trackingCode":"","pickupCode":"1234"}""",
            """{"trackingCode":"TEST","pickupCode":" "}""",
            """{"trackingCode":"TEST"}""",
            """{"trackingCode":"${"X".repeat(129)}","pickupCode":"1234"}""",
            """{"trackingCode":"TEST","pickupCode":"1234","notes":"${"X".repeat(501)}"}""",
            """{"trackingCode":"TEST","pickupCode":"1234","extra":true}"""
        )

        invalidBodies.forEach { body ->
            assertEquals(HttpStatusCode.BadRequest,
                client.write(f.path, f.requester, body).status)
        }

        assertEquals(0L, ds.count("SELECT count(*) FROM pickup_details"))
    }

    private fun ciphertext(ds: DataSource): List<ByteArray> =
        ds.connection.use { c ->
            c.createStatement().use { stmt ->
                stmt.executeQuery(
                    "SELECT tracking_ciphertext, pickup_ciphertext, notes_ciphertext FROM pickup_details"
                ).use { rs ->
                    assertTrue(rs.next())
                    listOf(rs.getBytes(1), rs.getBytes(2), rs.getBytes(3))
                }
            }
        }

    @Test
    fun detailsAreEncryptedAndInactiveMatchesAreBlocked() = app { ds ->
        val f = client.fixture()

        assertEquals(HttpStatusCode.OK,
            client.write(f.path, f.requester, details).status)
        val first = ciphertext(ds)

        val plain = listOf("TEST-98765", "1234", "Demo package")
        first.zip(plain).forEach { (encrypted, value) ->
            assertTrue(encrypted.size > value.toByteArray().size)
            assertFalse(encrypted.contentEquals(value.toByteArray()))
        }

        assertEquals(HttpStatusCode.OK,
            client.write(f.path, f.requester, details).status)
        val second = ciphertext(ds)

        first.zip(second).forEach { (a, b) ->
            assertFalse(a.contentEquals(b))
        }

        assertEquals("TEST-98765",
            client.read(f.path, f.helper).field("trackingCode"))

        ds.connection.use { c ->
            c.prepareStatement(
                "UPDATE matches SET status = 'CANCELLED' WHERE id = ?"
            ).use { stmt ->
                stmt.setObject(1, UUID.fromString(f.matchId))
                stmt.executeUpdate()
            }
        }

        assertEquals(HttpStatusCode.NotFound,
            client.read(f.path, f.requester).status)
        assertEquals(HttpStatusCode.NotFound,
            client.read(f.path, f.helper).status)
        assertEquals(HttpStatusCode.NotFound,
            client.write(f.path, f.requester, details).status)
    }
}
