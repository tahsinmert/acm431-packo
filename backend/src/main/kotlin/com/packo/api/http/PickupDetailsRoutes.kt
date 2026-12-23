package com.packo.api.http

import com.packo.api.security.studentId
import com.packo.api.service.PickupDetailsService
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Route.pickupDetailsRoutes(service: PickupDetailsService) {

    put("/matches/{id}/pickup-details") {
        call.response.header("Cache-Control", "no-store")
        val student = call.studentId()
        val id = parseUuid(call.parameters["id"])
        val details = readPickupDetails(call)

        call.respond(withContext(Dispatchers.IO) {
            service.put(student, id, details)
        })
    }

    get("/matches/{id}/pickup-details") {
        call.response.header("Cache-Control", "no-store")
        val student = call.studentId()
        val id = parseUuid(call.parameters["id"])

        call.respond(withContext(Dispatchers.IO) {
            service.get(student, id)
        })
    }
}
