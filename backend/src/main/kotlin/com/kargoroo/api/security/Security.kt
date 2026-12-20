package com.kargoroo.api.security

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.kargoroo.api.config.AppConfig
import com.kargoroo.api.http.ApiError
import com.kargoroo.api.http.ErrorCodes
import com.kargoroo.api.http.requestId
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.auth.principal
import io.ktor.server.response.header
import io.ktor.server.response.respond
import java.time.Instant
import java.util.UUID

/*
 * ÜYE 1 — Erişim token'ı (JWT)
 *
 * Mobil uygulama her istekte "Authorization: Bearer <token>" gönderir. Token'ın
 * içinde öğrencinin kimliği (sub) ve bitiş zamanı (exp) vardır; sunucu imzasına
 * bakarak token'ın bize ait ve süresi geçmemiş olduğunu doğrular.
 *
 * ÖNEMLİ: Öğrencinin kimliği sadece token'dan okunur. İstek gövdesinden "ben şu
 * öğrenciyim" bilgisi alsaydık herkes başkası adına talep açabilirdi.
 *
 * Şimdilik token'ı kendimiz üretiyoruz (HS256, ortak gizli anahtar). Üniversite
 * girişi (OpenID Connect) kararlaştırılınca sadece bu dosya değişir; geri kalan
 * kod değişmez, çünkü hepsi "token'dan öğrenci kimliği al" diyor.
 */
class TokenService(private val config: AppConfig) {
    private val algorithm = Algorithm.HMAC256(config.jwtSecret)

    val verifier: JWTVerifier = JWT.require(algorithm)
        .withIssuer(config.jwtIssuer)
        .withAudience(config.jwtAudience)
        .build()

    fun issue(studentId: UUID): String {
        val now = Instant.now()
        return JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(studentId.toString())
            .withIssuedAt(now)
            .withExpiresAt(now.plusSeconds(config.jwtTtlSeconds))
            .sign(algorithm)
    }

    val ttlSeconds: Long get() = config.jwtTtlSeconds
}

fun Application.configureSecurity(tokens: TokenService) {
    install(Authentication) {
        jwt("jwt") {
            verifier(tokens.verifier)

            // İmza doğru olsa bile sub alanı geçerli bir UUID değilse reddederiz.
            validate { credential ->
                val subject = credential.payload.subject
                if (subject != null && runCatching { UUID.fromString(subject) }.isSuccess) {
                    JWTPrincipal(credential.payload)
                } else {
                    null
                }
            }

            // Token yok, bozuk veya süresi geçmişse sözleşmedeki 401 yanıtı döner.
            challenge { _, _ ->
                call.response.header(HttpHeaders.WWWAuthenticate, "Bearer")
                call.respond(
                    HttpStatusCode.Unauthorized,
                    ApiError(ErrorCodes.UNAUTHORIZED, call.requestId()),
                )
            }
        }
    }
}

/** Token'daki öğrenci kimliği. Sadece authenticate("jwt") içinde çağrılmalı. */
fun ApplicationCall.studentId(): UUID =
    UUID.fromString(principal<JWTPrincipal>()!!.payload.subject)
