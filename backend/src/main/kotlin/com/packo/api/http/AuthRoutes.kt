package com.packo.api.http

import com.packo.api.security.LoginThrottle
import com.packo.api.service.AuthService
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.origin
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

/* ÜYE 1: kayıt, giriş, token yenileme ve parola sıfırlama (token istemez). */
@Serializable data class RegisterRequest(val studentNumber: String, val email: String, val firstName: String, val lastName: String, val password: String)
@Serializable data class EmailRequest(val email: String)
@Serializable data class CodeRequest(val email: String, val code: String)
@Serializable data class ResetRequest(val email: String, val code: String, val newPassword: String)
@Serializable data class RefreshRequest(val refreshToken: String)
@Serializable data class OidcRequest(val idToken: String)
@Serializable data class CodeSent(val devCode: String? = null)
@Serializable data class Session(val accessToken: String, val refreshToken: String, val expiresInSeconds: Long, val tokenType: String = "Bearer")

fun Route.authRoutes(auth: AuthService) {
    val logins = LoginThrottle()
    val mails = LoginThrottle()

    fun ApplicationCall.limit(throttle: LoginThrottle, id: String): String {
        val key = "${id.lowercase()}|${request.origin.remoteHost}"
        throttle.tryAcquire(key)?.let {
            response.header(HttpHeaders.RetryAfter, it.toString())
            throw ApiException(HttpStatusCode.TooManyRequests, ErrorCodes.TOO_MANY_ATTEMPTS)
        }
        return key
    }

    route("/auth") {
        post("/register") {
            val r = call.body<RegisterRequest>()
            call.limit(mails, "register")
            call.respond(HttpStatusCode.Created, io { auth.register(r) })
        }
        post("/verify") {
            val r = call.body<CodeRequest>()
            call.limit(logins, "verify:${r.email}")
            call.respond(io { auth.verify(r) })
        }
        post("/login") {
            val r = call.body<LoginRequest>()
            val key = call.limit(logins, r.studentNumber)
            val session = io { auth.login(r) }
            logins.reset(key)
            call.respond(session)
        }
        post("/refresh") {
            val r = call.body<RefreshRequest>()
            call.respond(io { auth.refresh(r.refreshToken) })
        }
        post("/logout") {
            val r = call.body<RefreshRequest>()
            io { auth.logout(r.refreshToken) }
            call.respond(HttpStatusCode.NoContent)
        }
        post("/password/forgot") {
            val r = call.body<EmailRequest>()
            call.limit(mails, "forgot:${r.email}")
            call.respond(HttpStatusCode.Accepted, io { auth.forgot(r.email) })
        }
        post("/password/reset") {
            val r = call.body<ResetRequest>()
            call.limit(logins, "reset:${r.email}")
            io { auth.reset(r) }
            call.respond(HttpStatusCode.NoContent)
        }
        post("/oidc") {
            val r = call.body<OidcRequest>()
            call.respond(io { auth.oidc(r.idToken) })
        }
    }
}
