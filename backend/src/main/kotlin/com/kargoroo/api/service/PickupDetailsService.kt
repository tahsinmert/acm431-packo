package com.kargoroo.api.service

import com.kargoroo.api.db.Database
import com.kargoroo.api.db.select
import com.kargoroo.api.db.update
import com.kargoroo.api.http.PickupDetailsDto
import com.kargoroo.api.http.notFound
import com.kargoroo.api.security.DetailsCipher
import java.util.UUID

class PickupDetailsService(
    private val db: Database,
    private val cipher: DetailsCipher
) {
    fun put(
        studentId: UUID,
        matchId: UUID,
        details: PickupDetailsDto
    ): PickupDetailsDto = db.tx { c ->

        val allowed = c.select(
            """
            SELECT id FROM matches
            WHERE id = ? AND requester_id = ?
            AND status = 'MATCHED' FOR UPDATE
            """.trimIndent(),
            matchId, studentId
        ) { it.getObject("id") }.isNotEmpty()

        if (!allowed) throw notFound()

        c.update(
            """
            INSERT INTO pickup_details
                (match_id, tracking_ciphertext,
                 pickup_ciphertext, notes_ciphertext)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (match_id) DO UPDATE SET
                tracking_ciphertext = EXCLUDED.tracking_ciphertext,
                pickup_ciphertext = EXCLUDED.pickup_ciphertext,
                notes_ciphertext = EXCLUDED.notes_ciphertext,
                updated_at = now()
            """.trimIndent(),
            matchId,
            cipher.encrypt(matchId, "tracking", details.trackingCode),
            cipher.encrypt(matchId, "pickup", details.pickupCode),
            details.notes?.let {
                cipher.encrypt(matchId, "notes", it)
            }
        )

        details
    }

    fun get(
        studentId: UUID,
        matchId: UUID
    ): PickupDetailsDto = db.tx { c ->
        c.select(
            """
            SELECT d.tracking_ciphertext,
                   d.pickup_ciphertext,
                   d.notes_ciphertext
            FROM pickup_details d
            JOIN matches m ON d.match_id = m.id
            WHERE d.match_id = ?
            AND (m.requester_id = ? OR m.helper_id = ?)
            AND m.status = 'MATCHED'
            """.trimIndent(),
            matchId, studentId, studentId
        ) { rs ->
            PickupDetailsDto(
                trackingCode = cipher.decrypt(
                    matchId, "tracking",
                    rs.getBytes("tracking_ciphertext")
                ),
                pickupCode = cipher.decrypt(
                    matchId, "pickup",
                    rs.getBytes("pickup_ciphertext")
                ),
                notes = rs.getBytes("notes_ciphertext")?.let {
                    cipher.decrypt(matchId, "notes", it)
                }
            )
        }.firstOrNull() ?: throw notFound()
    }
}
