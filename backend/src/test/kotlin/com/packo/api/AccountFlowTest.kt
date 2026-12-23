package com.packo.api

import com.packo.api.config.AppConfig
import com.packo.api.db.DevData
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.*
import org.junit.jupiter.api.Test
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.assertEquals

/* ÜYE 1: hesap, kredi, ceza ve başvuru uçları. */
class AccountFlowTest {
    private val adminKey = "test-yonetici-anahtari-en-az-32-karakter"
    private val carrier = DevData.carrierA.toString()

    private fun app(block: suspend ApplicationTestBuilder.(DataSource) -> Unit) {
        val ds = TestDatabase.fresh()
        testApplication {
            application { module(AppConfig.forTests().copy(adminApiKey = adminKey), ds) }
            block(ds)
        }
    }

    private suspend fun HttpResponse.json() = Json.parseToJsonElement(bodyAsText())
    private fun JsonElement.str(name: String) = jsonObject[name]!!.jsonPrimitive.content

    private suspend fun ApplicationTestBuilder.send(
        path: String, body: String, token: String? = null, admin: Boolean = false,
    ): HttpResponse = client.post(path) {
        token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
        if (admin) header("X-Admin-Key", adminKey)
        header("Idempotency-Key", UUID.randomUUID().toString())
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun ApplicationTestBuilder.read(path: String, token: String) =
        client.get(path) { header(HttpHeaders.Authorization, "Bearer $token") }.json()

    private suspend fun ApplicationTestBuilder.login(number: String) =
        send("/auth/login", """{"studentNumber":"$number","password":"${DevData.PASSWORD}"}""").json().str("accessToken")

    @Test
    fun `register, verify, rotate refresh token and reset password`() = app {
        val email = "yeni@std.yeditepe.edu.tr"
        val register = """{"studentNumber":"20269999","email":"$email","firstName":"Yeni","lastName":"Test","password":"parola123"}"""
        val code = send("/auth/register", register).json().str("devCode")
        assertEquals(HttpStatusCode.Conflict, send("/auth/register", register).status)
        val wrong = if (code == "000000") "111111" else "000000"
        assertEquals(HttpStatusCode.BadRequest, send("/auth/verify", """{"email":"$email","code":"$wrong"}""").status)
        val refresh = send("/auth/verify", """{"email":"$email","code":"$code"}""").json().str("refreshToken")

        val body = """{"refreshToken":"$refresh"}"""
        val second = send("/auth/refresh", body).json().str("refreshToken")
        assertEquals(HttpStatusCode.Unauthorized, send("/auth/refresh", body).status)

        val reset = send("/auth/password/forgot", """{"email":"$email"}""").json().str("devCode")
        val done = send("/auth/password/reset", """{"email":"$email","code":"$reset","newPassword":"yeniparola1"}""")
        assertEquals(HttpStatusCode.NoContent, done.status)
        assertEquals(HttpStatusCode.Unauthorized, send("/auth/refresh", """{"refreshToken":"$second"}""").status)
        assertEquals(HttpStatusCode.OK, send("/auth/login", """{"studentNumber":"20269999","password":"yeniparola1"}""").status)
    }

    @Test
    fun `credits are spent, returned and limited`() = app { ds ->
        val a = login("20260001")
        val request = """{"carrierId":"$carrier"}"""
        repeat(3) { assertEquals(HttpStatusCode.Created, send("/v1/pickup-requests", request, a).status) }
        assertEquals("NO_CREDITS", send("/v1/pickup-requests", request, a).json().str("code"))
        assertEquals("OUT_OF_CREDITS", read("/v1/me/standing", a).str("state"))
        ds.withConnection { it.createStatement().execute("UPDATE pickup_requests SET status = 'CANCELLED'") }
        assertEquals("3", read("/v1/me/standing", a).str("credits"))
    }

    @Test
    fun `profile, history, report, sanction and appeal`() = app {
        val a = login("20260001")
        val b = login("20260002")
        val request = """{"carrierId":"$carrier"}"""
        send("/v1/pickup-requests", request, a)
        send("/v1/help-offers", request, b)

        client.patch("/v1/me") {
            header(HttpHeaders.Authorization, "Bearer $a")
            setBody("""{"dorm":"Kuzey 2"}""")
        }
        assertEquals("Kuzey 2", read("/v1/me", a).str("dorm"))
        assertEquals(1, read("/v1/me/entries", a).jsonArray.size)
        val matchId = read("/v1/me/history", a).jsonArray.single().str("matchId")

        val report = """{"matchId":"$matchId","category":"DAMAGED","description":"crushed"}"""
        val caseId = send("/v1/reports", report, a).json().str("id")
        assertEquals(HttpStatusCode.Conflict, send("/v1/reports", report, a).status)
        assertEquals(HttpStatusCode.NotFound, send("/v1/reports", report, login("20260003")).status)
        assertEquals(HttpStatusCode.OK, send("/v1/reports/$caseId/reply", """{"reply":"not me"}""", b).status)

        val violation = """{"studentNumber":"20260002","rule":"DAMAGE"}"""
        assertEquals(HttpStatusCode.NotFound, send("/admin/violations", violation).status)
        val sanctionId = send("/admin/violations", violation, admin = true).json().str("id")
        assertEquals("SUSPENDED", read("/v1/me/standing", b).str("state"))
        assertEquals("ACCOUNT_SUSPENDED", send("/v1/help-offers", request, b).json().str("code"))

        val appeal = send("/v1/appeals", """{"sanctionId":"$sanctionId","explanation":"hospital"}""", b).json().str("id")
        send("/admin/cases/$appeal/decision", """{"decision":"APPROVED"}""", admin = true)
        assertEquals("GOOD", read("/v1/me/standing", b).str("state"))
    }
}
