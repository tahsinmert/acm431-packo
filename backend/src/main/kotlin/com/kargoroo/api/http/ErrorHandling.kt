package com.kargoroo.api.http

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callId
import io.ktor.server.plugins.callid.generate
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/*
 * ÜYE 1 — İstek numarası ve hata yönetimi
 *
 * 1) CallId: her HTTP isteğine "req_..." biçiminde bir numara verir. Bu numara
 *    hem hata yanıtındaki requestId alanına hem de log satırlarına yazılır.
 *    Bir öğrenci "hata aldım" dediğinde numarayı sorup logda tam o isteği buluruz.
 *
 * 2) StatusPages: fırlatılan istisnaları HTTP yanıtına çevirir.
 *    - ApiException  -> bizim bildiğimiz hata (400, 403, 404, 409 ...)
 *    - diğer her şey -> 500. İçeride ne olduğunu istemciye söylemiyoruz (güvenlik),
 *      ayrıntı sadece loga yazılıyor.
 */
fun Application.configureErrorHandling() {
    install(CallId) {
        generate { "req_" + UUID.randomUUID().toString().replace("-", "").take(12) }
        replyToHeader("X-Request-Id")
    }

    install(CallLogging)

    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(cause.status, ApiError(cause.code, call.requestId()))
        }
        exception<Throwable> { call, cause ->
            // İstemci bağlantıyı keserse oluşan iptal normaldir, hata sayılmaz.
            if (cause is CancellationException) throw cause
            call.application.environment.log.error("[${call.requestId()}] beklenmeyen hata", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiError(ErrorCodes.INTERNAL_ERROR, call.requestId()),
            )
        }
    }
}

fun ApplicationCall.requestId(): String = callId ?: "req_unknown"
