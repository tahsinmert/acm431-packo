package com.kargoroo.api.security

import com.kargoroo.api.db.Database
import com.kargoroo.api.db.select
import com.kargoroo.api.http.ApiException
import com.kargoroo.api.http.AppJson
import com.kargoroo.api.http.ErrorCodes
import com.kargoroo.api.http.LoginRequest
import com.kargoroo.api.http.LoginResponse
import com.kargoroo.api.http.invalidRequest
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.origin
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.util.UUID

/*
 * ÜYE 1 — Geliştirme amaçlı giriş
 *
 * POST /dev/login  { "studentNumber": "...", "password": "..." }
 *
 * Teknik dokümanda "test ortamı iki hesap için erişim token'ı verir" demiştik.
 * Gerçek giriş (üniversite hesabı) henüz yok, bu endpoint o boşluğu doldurur.
 * Sadece DEV_MODE=true iken Main.kt bu rotayı ekler; canlıda bu adres hiç yoktur.
 */
fun Route.devLoginRoute(
    db: Database,
    tokens: TokenService,
    hasher: PasswordHasher,
    throttle: LoginThrottle = LoginThrottle(),
) {
    // Olmayan öğrenci numarasında da parola kontrolü yapılsın diye sahte bir hash.
    val dummyHash = hasher.hash(UUID.randomUUID().toString())

    post("/dev/login") {
        val request = try {
            AppJson.decodeFromString<LoginRequest>(call.receiveText())
        } catch (e: SerializationException) {
            throw invalidRequest()
        } catch (e: IllegalArgumentException) {
            throw invalidRequest()
        }

        val throttleKey = "${request.studentNumber}|${call.request.origin.remoteHost}"
        throttle.tryAcquire(throttleKey)?.let { waitSeconds ->
            call.response.header(HttpHeaders.RetryAfter, waitSeconds.toString())
            throw ApiException(HttpStatusCode.TooManyRequests, ErrorCodes.TOO_MANY_ATTEMPTS)
        }

        // Argon2 hesaplaması yavaş ve işlemciyi yorar; sunucunun ana iş parçacıklarını
        // bloklamasın diye IO havuzunda çalıştırıyoruz.
        val student = withContext(Dispatchers.IO) {
            db.tx { c ->
                c.select(
                    "SELECT id, password_hash FROM students WHERE student_number = ?",
                    request.studentNumber,
                ) { rs -> rs.getObject("id", UUID::class.java) to rs.getString("password_hash") }
                    .firstOrNull()
            }
        }

        // Numara yanlışsa da aynı süre harcanır; yanıt süresinden numara tahmin edilemez.
        val ok = withContext(Dispatchers.IO) {
            hasher.verify(request.password, student?.second ?: dummyHash)
        }
        if (student == null || !ok) {
            // Hangisinin yanlış olduğunu söylemiyoruz; öğrenci numarası tahmin edilmesin.
            throw ApiException(HttpStatusCode.Unauthorized, ErrorCodes.UNAUTHORIZED)
        }

        throttle.reset(throttleKey)

        call.respond(
            LoginResponse(
                accessToken = tokens.issue(student.first),
                tokenType = "Bearer",
                expiresInSeconds = tokens.ttlSeconds,
            ),
        )
    }
}
