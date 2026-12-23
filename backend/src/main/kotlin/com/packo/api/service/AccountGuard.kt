package com.packo.api.service

import com.packo.api.db.select
import com.packo.api.db.update
import com.packo.api.http.ApiException
import com.packo.api.http.ErrorCodes
import io.ktor.http.HttpStatusCode
import java.sql.Connection
import java.util.UUID

/* ÜYE 1: talep/teklif açmadan önce ceza ve kredi kontrolü (aynı transaction içinde). */
object AccountGuard {
    fun onCreate(c: Connection, studentId: UUID, kind: EntryKind) {
        val active = c.select(
            "SELECT action FROM sanctions WHERE student_id = ? AND revoked_at IS NULL " +
                "AND (action = 'BAN' OR ends_at > now())",
            studentId,
        ) { it.getString(1) }
        if (active.any { it == "BAN" || it == "SUSPEND" || it == "FREEZE" }) deny(ErrorCodes.ACCOUNT_SUSPENDED)
        if (kind == EntryKind.OFFER && "PAUSE" in active) deny(ErrorCodes.COLLECTING_PAUSED)
        if (kind == EntryKind.REQUEST) {
            expireBonus(c, studentId)
            // Tek UPDATE: aynı anda gelen iki istek aynı krediyi harcayamaz.
            val spent = c.update("UPDATE students SET credits = credits - 1 WHERE id = ? AND credits > 0", studentId)
            if (spent == 0) deny(ErrorCodes.NO_CREDITS)
        }
    }

    fun expireBonus(c: Connection, studentId: UUID) {
        c.update(
            "UPDATE students SET credits = LEAST(credits, 3), credit_bonus_until = NULL " +
                "WHERE id = ? AND credit_bonus_until <= now()",
            studentId,
        )
    }

    private fun deny(code: String): Nothing = throw ApiException(HttpStatusCode.Forbidden, code)
}
