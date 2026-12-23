package com.packo.api.http

import com.packo.api.security.studentId
import com.packo.api.service.ProfileService
import com.packo.api.service.StandingService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import java.security.MessageDigest

/* Üye 1 + sahipsiz kısımlar: /v1 altındaki hesap uçları ve Student Affairs yönetim uçları. */
@Serializable data class Profile(val studentNumber: String, val email: String, val firstName: String, val lastName: String, val phone: String?, val dorm: String?, val notificationsEnabled: Boolean)
@Serializable data class ProfileUpdate(val phone: String? = null, val dorm: String? = null, val notificationsEnabled: Boolean? = null)
@Serializable data class ActiveEntry(val id: String, val kind: String, val status: String, val carrierId: String, val carrierName: String, val matchId: String?, val createdAt: String)
@Serializable data class HistoryItem(val matchId: String, val carrier: String, val status: String, val role: String, val partnerName: String, val partnerEmail: String?, val updatedAt: String)
@Serializable data class Sanction(val id: String, val rule: String, val action: String, val createdAt: String, val endsAt: String?)
@Serializable data class Standing(val state: String, val credits: Int, val maxCredits: Int, val delivered: Int, val requested: Int, val warnings: Int, val sanctions: List<Sanction>)
@Serializable data class Case(val id: String, val type: String, val status: String, val category: String?, val description: String, val matchId: String?, val sanctionId: String?, val reply: String?, val replyDue: String?, val decisionNote: String?, val createdAt: String, val openedByMe: Boolean)
@Serializable data class ReportRequest(val matchId: String, val category: String, val description: String)
@Serializable data class ReplyRequest(val reply: String)
@Serializable data class AppealRequest(val sanctionId: String, val explanation: String)
@Serializable data class ExceptionRequest(val reason: String, val explanation: String)
@Serializable data class ViolationRequest(val studentNumber: String, val rule: String)
@Serializable data class DecisionRequest(val decision: String, val note: String? = null)

private fun ApplicationCall.id() = uuid(parameters["id"])

fun Route.accountRoutes(profiles: ProfileService, standing: StandingService) {
    get("/me") { val me = call.studentId(); call.respond(io { profiles.profile(me) }) }
    // PUT de kabul edilir: JVM'deki HttpURLConnection PATCH gönderemiyor. Boş alanlar değişmez.
    suspend fun ApplicationCall.updateProfile() {
        val me = studentId(); val body = body<ProfileUpdate>()
        respond(io { profiles.update(me, body) })
    }
    patch("/me") { call.updateProfile() }
    put("/me") { call.updateProfile() }
    get("/me/entries") { val me = call.studentId(); call.respond(io { profiles.activeEntries(me) }) }
    get("/me/history") { val me = call.studentId(); call.respond(io { profiles.history(me) }) }
    get("/me/standing") { val me = call.studentId(); call.respond(io { standing.standing(me) }) }
    get("/cases") { val me = call.studentId(); call.respond(io { standing.cases(me) }) }
    get("/cases/{id}") { val me = call.studentId(); val id = call.id(); call.respond(io { standing.case(me, id) }) }
    post("/reports") {
        val me = call.studentId(); val body = call.body<ReportRequest>()
        call.respond(HttpStatusCode.Created, io { standing.report(me, body) })
    }
    post("/reports/{id}/reply") {
        val me = call.studentId(); val id = call.id(); val body = call.body<ReplyRequest>()
        call.respond(io { standing.reply(me, id, body.reply) })
    }
    post("/appeals") {
        val me = call.studentId(); val body = call.body<AppealRequest>()
        call.respond(HttpStatusCode.Created, io { standing.appeal(me, body) })
    }
    post("/credit-exceptions") {
        val me = call.studentId(); val body = call.body<ExceptionRequest>()
        call.respond(HttpStatusCode.Created, io { standing.exception(me, body) })
    }
}

/** Sadece ADMIN_API_KEY ayarlıysa eklenir. Yanlış anahtar 404 alır. */
fun Route.adminRoutes(standing: StandingService, adminKey: String) {
    fun ApplicationCall.requireAdmin() {
        val given = request.headers["X-Admin-Key"].orEmpty()
        if (!MessageDigest.isEqual(given.toByteArray(), adminKey.toByteArray())) throw notFound()
    }
    route("/admin") {
        post("/violations") {
            call.requireAdmin()
            val body = call.body<ViolationRequest>()
            call.respond(HttpStatusCode.Created, io { standing.violation(body.studentNumber, body.rule) })
        }
        get("/cases") { call.requireAdmin(); call.respond(io { standing.openCases() }) }
        post("/cases/{id}/decision") {
            call.requireAdmin()
            val id = call.id(); val body = call.body<DecisionRequest>()
            call.respond(io { standing.decide(id, body) })
        }
    }
}
