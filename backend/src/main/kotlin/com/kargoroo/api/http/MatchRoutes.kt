package com.kargoroo.api.http

import com.kargoroo.api.security.studentId
import com.kargoroo.api.service.EntryService
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * ÜYE 2 — GET /v1/matches/{id}
 *
 * Eşleşmeyi sadece iki katılımcı okuyabilir. Ayrıca viewerRole (REQUESTER veya
 * HELPER) istemcinin seçtiği butondan değil, eşleşme kaydındaki gerçek duruma
 * bakılarak sunucuda hesaplanır. Böylece aynı eşleşmeyi talep sahibi REQUESTER,
 * yardım eden HELPER olarak görür.
 */
fun Route.matchRoutes(service: EntryService) {
    get("/matches/{id}") {
        val studentId = call.studentId()
        val id = parseUuid(call.parameters["id"])

        val match = withContext(Dispatchers.IO) { service.getMatch(studentId, id) }
            ?: throw notFound()

        call.respond(
            MatchDto(
                matchId = match.id.toString(),
                carrierId = match.carrierId.toString(),
                status = match.status,
                viewerRole = match.viewerRole,
            ),
        )
    }
}
