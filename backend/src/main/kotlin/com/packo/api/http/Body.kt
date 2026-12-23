package com.packo.api.http

import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.util.UUID

/* ÜYE 1: gövde okuma ve ortak küçük yardımcılar. */
suspend inline fun <reified T> ApplicationCall.body(): T = try {
    AppJson.decodeFromString<T>(receiveText())
} catch (e: SerializationException) {
    throw invalidRequest()
} catch (e: IllegalArgumentException) {
    throw invalidRequest()
}

suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

fun uuid(value: String?): UUID =
    runCatching { UUID.fromString(value) }.getOrNull() ?: throw invalidRequest()

fun text(value: String, max: Int = 1000): String =
    value.trim().also { if (it.isEmpty() || it.length > max) throw invalidRequest() }
