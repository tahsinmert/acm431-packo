package com.packo.api.service

import com.packo.api.db.Database
import com.packo.api.db.select
import com.packo.api.db.update
import com.packo.api.http.*
import io.ktor.http.HttpStatusCode
import java.sql.Connection
import java.sql.ResultSet
import java.util.UUID

/* SAHİPSİZ KISIMLAR (Üye 1): güven durumu, cezalar, şikâyet, itiraz ve kredi istisnası. */
class StandingService(private val db: Database) {

    /** Topluluk kuralları: aynı ihlalin 1., 2., 3. ... tekrarında uygulanacak ceza (işlem, gün). */
    private val ladder = mapOf(
        "NO_SHOW" to listOf("WARNING" to 0, "WARNING" to 0, "SUSPEND" to 3, "SUSPEND" to 7),
        "COLLECTOR_CANCEL" to listOf("WARNING" to 0, "PAUSE" to 3, "PAUSE" to 7),
        "LATE_DELIVERY" to listOf("WARNING" to 0, "SUSPEND" to 7),
        "FALSE_INFO" to listOf("WARNING" to 0, "SUSPEND" to 14, "SUSPEND" to 30),
        "DAMAGE" to listOf("SUSPEND" to 14, "SUSPEND" to 60),
        "LOSS_THEFT" to listOf("FREEZE" to 7, "BAN" to 0),
        "HARASSMENT" to listOf("FREEZE" to 7, "SUSPEND" to 30, "BAN" to 0),
    )

    fun standing(id: UUID): Standing = db.tx { c ->
        AccountGuard.expireBonus(c, id)
        val (credits, max) = c.select(
            "SELECT credits, CASE WHEN credit_bonus_until > now() THEN 5 ELSE 3 END FROM students WHERE id = ?", id,
        ) { it.getInt(1) to it.getInt(2) }.firstOrNull() ?: throw notFound()
        val sanctions = c.select(
            "SELECT * FROM sanctions WHERE student_id = ? AND revoked_at IS NULL " +
                "AND (action = 'BAN' OR ends_at > now() OR created_at > now() - interval '90 days') " +
                "ORDER BY created_at DESC", id,
        ) { it.sanction() }
        val active = c.select(
            "SELECT action FROM sanctions WHERE student_id = ? AND revoked_at IS NULL " +
                "AND (action = 'BAN' OR ends_at > now())", id,
        ) { it.getString(1) }
        val warnings = c.count(
            "SELECT count(*) FROM sanctions WHERE student_id = ? AND revoked_at IS NULL " +
                "AND created_at > now() - interval '90 days'", id,
        )
        val state = when {
            "BAN" in active -> "CLOSED"
            "SUSPEND" in active || "FREEZE" in active -> "SUSPENDED"
            "PAUSE" in active -> "COLLECTING_PAUSED"
            credits == 0 -> "OUT_OF_CREDITS"
            warnings > 0 -> "WARNED"
            else -> "GOOD"
        }
        Standing(
            state, credits, max,
            c.count("SELECT count(*) FROM matches WHERE helper_id = ? AND status = 'DELIVERED'", id),
            c.count("SELECT count(*) FROM pickup_requests WHERE student_id = ?", id),
            warnings, sanctions,
        )
    }

    /** Student Affairs bir ihlali onayladığında çağrılır; ceza merdivenden otomatik seçilir. */
    fun violation(studentNumber: String, rule: String): Sanction = db.tx { c ->
        val steps = ladder[rule] ?: throw invalidRequest()
        val id = c.select("SELECT id FROM students WHERE student_number = ? FOR UPDATE", studentNumber) {
            it.getObject(1, UUID::class.java)
        }.firstOrNull() ?: throw notFound()
        // Ağır ihlaller hiç silinmez; diğerleri 90 gün sayılır.
        val window = if (rule == "LOSS_THEFT" || rule == "HARASSMENT") 36500 else 90
        val before = c.count(
            "SELECT count(*) FROM sanctions WHERE student_id = ? AND rule = ? AND revoked_at IS NULL " +
                "AND created_at > now() - make_interval(days => ?)", id, rule, window,
        )
        val (action, days) = steps[minOf(before, steps.size - 1)]
        val sanction = c.select(
            "INSERT INTO sanctions (student_id, rule, action, ends_at) VALUES (?, ?, ?, " +
                "CASE WHEN ? > 0 THEN now() + make_interval(days => ?) END) RETURNING *",
            id, rule, action, days, days,
        ) { it.sanction() }.single()
        // Engellenen öğrencinin açık kayıtları eşleşmesin (iptalde kredi iade edilir).
        val tables = when (action) {
            "WARNING" -> emptyList()
            "PAUSE" -> listOf("help_offers")
            else -> listOf("help_offers", "pickup_requests")
        }
        tables.forEach {
            c.update("UPDATE $it SET status = 'CANCELLED', updated_at = now() WHERE student_id = ? AND status = 'OPEN'", id)
        }
        sanction
    }

    fun report(me: UUID, r: ReportRequest): Case = db.tx { c ->
        if (r.category !in CATEGORIES) throw invalidRequest()
        val matchId = uuid(r.matchId)
        // Sadece eşleşmenin tarafı; teslim edildiyse 24 saat içinde.
        val other = c.select(
            "SELECT CASE WHEN requester_id = ? THEN helper_id ELSE requester_id END FROM matches " +
                "WHERE id = ? AND (requester_id = ? OR helper_id = ?) " +
                "AND (status <> 'DELIVERED' OR updated_at > now() - interval '24 hours')",
            me, matchId, me, me,
        ) { it.getObject(1, UUID::class.java) }.firstOrNull() ?: throw notFound()
        insert(
            c, "INSERT INTO cases (type, student_id, other_id, match_id, category, description, reply_due) " +
                "VALUES ('REPORT', ?, ?, ?, ?, ?, now() + interval '48 hours')",
            me, other, matchId, r.category, text(r.description),
        )
    }

    fun reply(me: UUID, caseId: UUID, reply: String): Case = db.tx { c ->
        val n = c.update(
            "UPDATE cases SET reply = ? WHERE id = ? AND other_id = ? AND type = 'REPORT' " +
                "AND reply IS NULL AND reply_due > now() AND status = 'UNDER_REVIEW'",
            text(reply), caseId, me,
        )
        if (n == 0) throw notFound()
        find(c, caseId, me)
    }

    fun appeal(me: UUID, r: AppealRequest): Case = db.tx { c ->
        val sanctionId = uuid(r.sanctionId)
        c.select(
            "SELECT 1 FROM sanctions WHERE id = ? AND student_id = ? AND revoked_at IS NULL " +
                "AND created_at > now() - interval '7 days'", sanctionId, me,
        ) { }.firstOrNull() ?: throw notFound()
        insert(
            c, "INSERT INTO cases (type, student_id, sanction_id, description) VALUES ('APPEAL', ?, ?, ?)",
            me, sanctionId, text(r.explanation),
        )
    }

    fun exception(me: UUID, r: ExceptionRequest): Case = db.tx { c ->
        if (r.reason !in REASONS) throw invalidRequest()
        insert(
            c, "INSERT INTO cases (type, student_id, category, description) VALUES ('CREDIT_EXCEPTION', ?, ?, ?)",
            me, r.reason, text(r.explanation),
        )
    }

    fun cases(me: UUID): List<Case> = db.tx { c ->
        c.select("SELECT * FROM cases WHERE student_id = ? OR other_id = ? ORDER BY created_at DESC", me, me) {
            it.case(me)
        }
    }

    fun case(me: UUID, id: UUID): Case = db.tx { find(it, id, me) }

    fun openCases(): List<Case> = db.tx { c ->
        c.select("SELECT * FROM cases WHERE status = 'UNDER_REVIEW' ORDER BY created_at") { it.case(null) }
    }

    fun decide(caseId: UUID, d: DecisionRequest): Case = db.tx { c ->
        if (d.decision != "APPROVED" && d.decision != "REJECTED") throw invalidRequest()
        val found = c.select(
            "UPDATE cases SET status = ?, decision_note = ? WHERE id = ? AND status = 'UNDER_REVIEW' RETURNING *",
            d.decision, d.note, caseId,
        ) { rs -> Triple(rs.case(null), rs.getObject("student_id", UUID::class.java), rs.getObject("sanction_id")) }
            .firstOrNull() ?: throw notFound()
        val (case, student, sanction) = found
        if (d.decision == "APPROVED") {
            if (case.type == "APPEAL") c.update("UPDATE sanctions SET revoked_at = now() WHERE id = ?", sanction)
            if (case.type == "CREDIT_EXCEPTION") {
                c.update(
                    "UPDATE students SET credits = LEAST(credits + 2, 5), " +
                        "credit_bonus_until = now() + interval '30 days' WHERE id = ?", student,
                )
            }
        }
        case
    }

    private fun insert(c: Connection, sql: String, vararg params: Any?): Case =
        c.select("$sql ON CONFLICT DO NOTHING RETURNING *", *params) { it.case(it.getObject("student_id", UUID::class.java)) }
            .firstOrNull() ?: throw ApiException(HttpStatusCode.Conflict, ErrorCodes.CASE_EXISTS)

    private fun find(c: Connection, id: UUID, me: UUID): Case =
        c.select("SELECT * FROM cases WHERE id = ? AND (student_id = ? OR other_id = ?)", id, me, me) { it.case(me) }
            .firstOrNull() ?: throw notFound()

    private fun Connection.count(sql: String, vararg params: Any?): Int =
        select(sql, *params) { it.getInt(1) }.single()

    private fun ResultSet.sanction() = Sanction(
        getString("id"), getString("rule"), getString("action"),
        iso("created_at")!!, iso("ends_at"),
    )

    // viewer null = yönetici. Karşı taraf, şikâyet edenin öğrenci kimliğini görmez.
    private fun ResultSet.case(viewer: UUID?) = Case(
        getString("id"), getString("type"), getString("status"), getString("category"),
        getString("description"), getString("match_id"), getString("sanction_id"),
        getString("reply"), iso("reply_due"), getString("decision_note"), iso("created_at")!!,
        openedByMe = viewer != null && getObject("student_id") == viewer,
    )

    private companion object {
        val CATEGORIES = setOf("DAMAGED", "WRONG_PACKAGE", "MISSING_ITEMS", "NO_SHOW", "BEHAVIOUR", "OTHER")
        val REASONS = setOf("ILLNESS_OR_INJURY", "ACCESSIBILITY", "FAMILY_EMERGENCY", "OTHER")
    }
}

fun ResultSet.iso(column: String): String? = getTimestamp(column)?.toInstant()?.toString()
