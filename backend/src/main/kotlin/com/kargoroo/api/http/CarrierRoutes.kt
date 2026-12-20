package com.kargoroo.api.http

import com.kargoroo.api.service.EntryService
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * ÜYE 2 — GET /v1/carriers
 *
 * Android'deki firma seçim ekranı bu listeyi gösterecek. Sadece açık (is_enabled)
 * firmalar döner. Hiç firma yoksa hata değil, boş liste döner (sözleşmede böyle).
 *
 * Veritabanı çağrıları "bloklayan" çağrılardır. Ktor'un ana iş parçacıklarını
 * meşgul etmesin diye hepsini withContext(Dispatchers.IO) içinde çalıştırıyoruz.
 */
fun Route.carrierRoutes(service: EntryService) {
    get("/carriers") {
        val carriers = withContext(Dispatchers.IO) { service.listEnabledCarriers() }
        call.respond(carriers)
    }
}
