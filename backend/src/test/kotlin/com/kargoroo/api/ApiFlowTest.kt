package com.kargoroo.api

import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.db.DevData
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/*
 * ÜYE 2 ve ÜYE 1 — Uçtan uca API testleri
 *
 * Teknik dokümandaki "Geliştirme verisi" bölümündeki senaryoyu birebir uyguluyor:
 * A talep açar, B teklif açar, ikisi eşleşir, C eşleşmeyi göremez, D uygun değildir.
 * Her test gerçek HTTP isteği gönderir, gerçek PostgreSQL'e yazar.
 *
 * Demo sırasında "çalıştığını nereden biliyorsunuz?" sorusuna cevap bu dosya:
 *   ./gradlew test
 */
class ApiFlowTest {

    private val carrierA = DevData.carrierA.toString()
    private val carrierB = DevData.carrierB.toString()
    private val carrierC = DevData.carrierC.toString()

    /** Her test için yeni veritabanıyla uygulamayı başlatır. */
    private fun app(block: suspend ApplicationTestBuilder.(DataSource) -> Unit) {
        val ds = TestDatabase.fresh()
        testApplication {
            application { module(AppConfig.forTests(), ds) }
            block(ds)
        }
    }

    private fun parse(text: String): JsonElement = Json.parseToJsonElement(text)

    private suspend fun HttpClient.login(studentNumber: String): String {
        val response = post("/dev/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"studentNumber":"$studentNumber","password":"${DevData.PASSWORD}"}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        return parse(response.bodyAsText()).jsonObject["accessToken"]!!.jsonPrimitive.content
    }

    private suspend fun HttpClient.create(
        path: String,
        token: String,
        carrierId: String,
        key: String = UUID.randomUUID().toString(),
        body: String = """{"carrierId":"$carrierId"}""",
    ): HttpResponse = post(path) {
        header(HttpHeaders.Authorization, "Bearer $token")
        header("Idempotency-Key", key)
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun HttpClient.read(path: String, token: String): HttpResponse =
        get(path) { header(HttpHeaders.Authorization, "Bearer $token") }

    private suspend fun HttpResponse.field(name: String): String =
        parse(bodyAsText()).jsonObject[name]!!.jsonPrimitive.content

    @Test
    fun activeRecoveryReturnsOnlyOwnedActiveEntries() = app {
        val a = client.login("20260001")
        val b = client.login("20260002")
        val c = client.login("20260003")

        val id = client.create(
            "/v1/pickup-requests", a, carrierA
        ).field("requestId")

        val path = "/v1/pickup-requests/active/$carrierA"

        val own = client.read(path, a)
        assertEquals(HttpStatusCode.OK, own.status)
        assertEquals(
            listOf(id),
            (parse(own.bodyAsText()) as JsonArray)
                .map { it.jsonPrimitive.content }
        )

        val outsider = client.read(path, c)
        assertEquals(HttpStatusCode.OK, outsider.status)
        assertTrue(
            (parse(outsider.bodyAsText()) as JsonArray).isEmpty()
        )

        assertEquals(
            HttpStatusCode.Unauthorized,
            client.get(path).status
        )

        val offerId = client.create(
            "/v1/help-offers", b, carrierA
        ).field("offerId")

        val offers = client.read(
            "/v1/help-offers/active/$carrierA", b
        )

        assertEquals(
            listOf(offerId),
            (parse(offers.bodyAsText()) as JsonArray)
                .map { it.jsonPrimitive.content }
        )

        assertEquals(
            HttpStatusCode.BadRequest,
            client.read("/v1/pickup-requests/active/invalid", a).status
        )
    }

    @Test
    @DisplayName("A talep açar, B teklif açar, ikisi aynı eşleşmeye bağlanır")
    fun requestAndOfferGetMatched() = app {
        val a = client.login("20260001")
        val b = client.login("20260002")

        val requestId = client.create("/v1/pickup-requests", a, carrierA).also {
            assertEquals(HttpStatusCode.Created, it.status)
        }.field("requestId")

        // Karşı taraf yokken talep açık bekler ve matchId null olmalı.
        val open = client.read("/v1/pickup-requests/$requestId", a)
        assertEquals("OPEN", open.field("status"))
        assertEquals(JsonNull, parse(open.bodyAsText()).jsonObject["matchId"])

        val offerId = client.create("/v1/help-offers", b, carrierA).field("offerId")

        // Teklif gelince ikisi de MATCHED olur ve aynı matchId'yi taşır.
        val request = client.read("/v1/pickup-requests/$requestId", a)
        val offer = client.read("/v1/help-offers/$offerId", b)
        assertEquals("MATCHED", request.field("status"))
        assertEquals("MATCHED", offer.field("status"))
        val matchId = request.field("matchId")
        assertEquals(matchId, offer.field("matchId"))

        // Aynı eşleşme, iki öğrenciye farklı rolle görünür.
        assertEquals("REQUESTER", client.read("/v1/matches/$matchId", a).field("viewerRole"))
        assertEquals("HELPER", client.read("/v1/matches/$matchId", b).field("viewerRole"))
    }

    @Test
    @DisplayName("Eşleşmeyi ve kaydı başka bir öğrenci okuyamaz (404)")
    fun outsiderGetsNotFound() = app {
        val a = client.login("20260001")
        val b = client.login("20260002")
        val c = client.login("20260003")

        val requestId = client.create("/v1/pickup-requests", a, carrierA).field("requestId")
        client.create("/v1/help-offers", b, carrierA)
        val matchId = client.read("/v1/pickup-requests/$requestId", a).field("matchId")

        assertEquals(HttpStatusCode.NotFound, client.read("/v1/matches/$matchId", c).status)
        assertEquals(HttpStatusCode.NotFound, client.read("/v1/pickup-requests/$requestId", c).status)
    }

    @Test
    @DisplayName("Uygun olmayan öğrenci kayıt açamaz (403)")
    fun ineligibleStudentIsRejected() = app {
        val d = client.login("20260004")
        val response = client.create("/v1/pickup-requests", d, carrierA)
        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals("STUDENT_NOT_ELIGIBLE", response.field("code"))
        assertTrue(response.field("requestId").startsWith("req_"))
    }

    @Test
    @DisplayName("Kapalı firma 400 döner ve firma listesinde görünmez")
    fun disabledCarrierIsUnavailable() = app {
        val a = client.login("20260001")

        val response = client.create("/v1/pickup-requests", a, carrierC)
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals("CARRIER_UNAVAILABLE", response.field("code"))

        val list = parse(client.read("/v1/carriers", a).bodyAsText()) as JsonArray
        assertEquals(2, list.size) // sadece Firma A ve Firma B
    }

    @Test
    @DisplayName("Token yoksa veya bozuksa 401 ve WWW-Authenticate: Bearer")
    fun missingOrBadTokenIs401() = app {
        val noToken = client.get("/v1/carriers")
        assertEquals(HttpStatusCode.Unauthorized, noToken.status)
        assertEquals("Bearer", noToken.headers[HttpHeaders.WWWAuthenticate])
        assertEquals("UNAUTHORIZED", noToken.field("code"))

        assertEquals(HttpStatusCode.Unauthorized, client.read("/v1/carriers", "bozuk.token.degeri").status)
    }

    @Test
    @DisplayName("Geçersiz istekler 400 döner")
    fun invalidInputIs400() = app {
        val a = client.login("20260001")

        // gövdede fazladan alan (sözleşmede additionalProperties=false)
        assertEquals(
            HttpStatusCode.BadRequest,
            client.create("/v1/pickup-requests", a, carrierA, body = """{"carrierId":"$carrierA","extra":1}""").status,
        )
        // carrierId UUID değil
        assertEquals(
            HttpStatusCode.BadRequest,
            client.create("/v1/pickup-requests", a, carrierA, body = """{"carrierId":"1-1-1-1-1"}""").status,
        )
        // Idempotency-Key UUID değil
        assertEquals(
            HttpStatusCode.BadRequest,
            client.create("/v1/pickup-requests", a, carrierA, key = "abc").status,
        )
        // yol parametresi UUID değil
        assertEquals(HttpStatusCode.BadRequest, client.read("/v1/pickup-requests/abc", a).status)
    }

    @Test
    @DisplayName("Aynı Idempotency-Key tekrar gelirse aynı kayıt döner, ikinci kayıt açılmaz")
    fun idempotentReplayReturnsSameRecord() = app { ds ->
        val a = client.login("20260001")
        val key = UUID.randomUUID().toString()

        val first = client.create("/v1/pickup-requests", a, carrierA, key)
        val second = client.create("/v1/pickup-requests", a, carrierA, key)

        assertEquals(HttpStatusCode.Created, first.status)
        assertEquals(HttpStatusCode.Created, second.status)
        assertEquals(first.field("requestId"), second.field("requestId"))
        assertEquals(1, ds.count("SELECT count(*) FROM pickup_requests"))

        // Aynı anahtar başka firmayla gelirse 409.
        val conflict = client.create("/v1/pickup-requests", a, carrierB, key)
        assertEquals(HttpStatusCode.Conflict, conflict.status)
        assertEquals("IDEMPOTENCY_KEY_REUSED", conflict.field("code"))
    }

    @Test
    @DisplayName("Öğrenci kendi teklifiyle eşleşmez")
    fun studentDoesNotMatchWithSelf() = app {
        val a = client.login("20260001")
        val requestId = client.create("/v1/pickup-requests", a, carrierA).field("requestId")
        val offerId = client.create("/v1/help-offers", a, carrierA).field("offerId")

        assertEquals("OPEN", client.read("/v1/pickup-requests/$requestId", a).field("status"))
        assertEquals("OPEN", client.read("/v1/help-offers/$offerId", a).field("status"))
    }

    @Test
    @DisplayName("Farklı firma seçenler eşleşmez")
    fun differentCarriersDoNotMatch() = app {
        val a = client.login("20260001")
        val b = client.login("20260002")
        val requestId = client.create("/v1/pickup-requests", a, carrierA).field("requestId")
        client.create("/v1/help-offers", b, carrierB)

        val request = client.read("/v1/pickup-requests/$requestId", a)
        assertEquals("OPEN", request.field("status"))
        assertNotEquals("MATCHED", request.field("status"))
    }
}
