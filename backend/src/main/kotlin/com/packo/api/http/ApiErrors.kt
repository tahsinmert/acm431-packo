package com.packo.api.http

import io.ktor.http.HttpStatusCode

/*
 * ÜYE 1 — Hata kodları
 *
 * Sözleşmedeki (openapi.yaml) hata gövdesi her zaman {"code": ..., "requestId": ...}
 * biçimindedir. Servis ve route katmanı bir sorun bulduğunda ApiException fırlatır,
 * hatayı JSON'a çevirme işini ErrorHandling.kt tek bir yerde yapar. Böylece her
 * endpoint'te aynı hata kodunu tekrar tekrar yazmak zorunda kalmayız.
 */
class ApiException(val status: HttpStatusCode, val code: String) : RuntimeException(code)

object ErrorCodes {
    const val INVALID_REQUEST = "INVALID_REQUEST"
    const val CARRIER_UNAVAILABLE = "CARRIER_UNAVAILABLE"
    const val UNAUTHORIZED = "UNAUTHORIZED"
    const val STUDENT_NOT_ELIGIBLE = "STUDENT_NOT_ELIGIBLE"
    const val NOT_FOUND = "NOT_FOUND"
    const val TOO_MANY_ATTEMPTS = "TOO_MANY_ATTEMPTS"
    const val IDEMPOTENCY_KEY_REUSED = "IDEMPOTENCY_KEY_REUSED"

    const val ACCOUNT_EXISTS = "ACCOUNT_EXISTS"
    const val INVALID_CODE = "INVALID_CODE"
    const val MAIL_UNAVAILABLE = "MAIL_UNAVAILABLE"
    const val OIDC_UNAVAILABLE = "OIDC_UNAVAILABLE"
    const val NO_CREDITS = "NO_CREDITS"
    const val ACCOUNT_SUSPENDED = "ACCOUNT_SUSPENDED"
    const val COLLECTING_PAUSED = "COLLECTING_PAUSED"
    const val CASE_EXISTS = "CASE_EXISTS"

    // Sözleşmede yok. Beklenmeyen sunucu hataları için ayrı tuttuk.
    const val INTERNAL_ERROR = "INTERNAL_ERROR"
}

fun invalidRequest() = ApiException(HttpStatusCode.BadRequest, ErrorCodes.INVALID_REQUEST)
fun notFound() = ApiException(HttpStatusCode.NotFound, ErrorCodes.NOT_FOUND)
