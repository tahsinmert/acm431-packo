package com.kargoroo.api.http

import com.kargoroo.api.security.studentId
import com.kargoroo.api.service.EntryKind
import com.kargoroo.api.service.EntryService
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * ÜYE 2 — Talep ve teklif uç noktaları
 *
 *   POST /v1/pickup-requests      POST /v1/help-offers
 *   GET  /v1/pickup-requests/{id} GET  /v1/help-offers/{id}
 *
 * Talep ve teklif neredeyse aynı şekilde çalıştığı için tek bir fonksiyon iki kez
 * kullanılıyor; fark sadece EntryKind değerinde (REQUEST veya OFFER). Böylece aynı
 * kodu iki yere kopyalayıp birinde hata yapma riskini ortadan kaldırdık.
 *
 * POST'ta sıra: (1) token zaten doğrulandı, (2) Idempotency-Key başlığı, (3) gövde,
 * (4) servis. Öğrenci kimliği sadece token'dan alınır.
 *
 * Yanıt kodları: 201 oluştu, 400 geçersiz veri, 401 token yok, 403 uygun değil,
 * 404 kayıt yok veya senin değil, 409 aynı anahtar başka firmayla kullanılmış.
 */
fun Route.entryRoutes(kind: EntryKind, path: String, service: EntryService) {
    route(path) {
        post {
            val studentId = call.studentId()
            val key = parseUuid(call.request.headers["Idempotency-Key"])
            val carrierId = readCarrierSelection(call)

            val createdId = withContext(Dispatchers.IO) {
                service.create(studentId, kind, carrierId, key)
            }

            // İki dal ayrı yazıldı çünkü yanıt şekilleri farklı (requestId / offerId).
            if (kind == EntryKind.REQUEST) {
                call.respond(HttpStatusCode.Created, PickupRequestCreated(createdId.toString()))
            } else {
                call.respond(HttpStatusCode.Created, HelpOfferCreated(createdId.toString()))
            }
        }

        get("/active/{carrierId}") {
            val studentId = call.studentId()
            val carrierId = parseUuid(
                call.parameters["carrierId"]
            )

            call.respond(withContext(Dispatchers.IO) {
                service.listActiveEntries(
                    studentId, kind, carrierId
                )
            })
        }

        get("/{id}") {
            val studentId = call.studentId()
            val id = parseUuid(call.parameters["id"])

            // Başkasının kaydı için "yasak" demek yerine "yok" (404) deriz. Böylece
            // bir kaydın var olup olmadığı bile dışarıdan anlaşılamaz.
            val entry = withContext(Dispatchers.IO) { service.getEntry(studentId, kind, id) }
                ?: throw notFound()

            if (kind == EntryKind.REQUEST) {
                call.respond(
                    PickupRequestDto(
                        requestId = entry.id.toString(),
                        carrierId = entry.carrierId.toString(),
                        status = entry.status,
                        matchId = entry.matchId?.toString(),
                    ),
                )
            } else {
                call.respond(
                    HelpOfferDto(
                        offerId = entry.id.toString(),
                        carrierId = entry.carrierId.toString(),
                        status = entry.status,
                        matchId = entry.matchId?.toString(),
                    ),
                )
            }
        }
    }
}
