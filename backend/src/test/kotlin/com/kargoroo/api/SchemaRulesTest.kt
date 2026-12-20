package com.kargoroo.api

import com.kargoroo.api.db.Database
import com.kargoroo.api.db.DevData
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.sql.Connection
import java.sql.SQLException
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.fail

/*
 * ÜYE 4 — Veritabanı kuralları testi
 *
 * Kotlin kodunu tamamen atlayıp doğrudan SQL ile hatalı veri yazmayı deniyoruz.
 * Amaç: iş kurallarının sadece uygulama koduna değil, veritabanının kendisine de
 * yazılmış olduğunu göstermek. Kodda yarın biri hata yaparsa bile, PostgreSQL
 * yanlış kaydı reddeder.
 *
 * SQLSTATE kodları: 23505 = UNIQUE ihlali, 23514 = CHECK ihlali,
 * 23503 = yabancı anahtar (FOREIGN KEY) ihlali.
 */
class SchemaRulesTest {

    private fun newDb(): DataSource {
        val ds = TestDatabase.fresh()
        Database.migrate(ds)
        DevData.seed(Database(ds))
        return ds
    }

    private fun Connection.insertEntry(table: String, student: UUID, carrier: UUID): UUID {
        val id = UUID.randomUUID()
        prepareStatement("INSERT INTO $table (id, student_id, carrier_id) VALUES (?, ?, ?)").use {
            it.setObject(1, id); it.setObject(2, student); it.setObject(3, carrier); it.executeUpdate()
        }
        return id
    }

    private fun Connection.insertMatch(request: UUID, offer: UUID, carrier: UUID, requester: UUID, helper: UUID) {
        prepareStatement(
            "INSERT INTO matches (request_id, offer_id, carrier_id, requester_id, helper_id) VALUES (?, ?, ?, ?, ?)",
        ).use {
            it.setObject(1, request); it.setObject(2, offer); it.setObject(3, carrier)
            it.setObject(4, requester); it.setObject(5, helper); it.executeUpdate()
        }
    }

    private fun expectSqlState(state: String, block: () -> Unit) {
        try {
            block()
            fail("Veritabanı hatalı kaydı kabul etti, $state bekleniyordu.")
        } catch (e: SQLException) {
            assertEquals(state, e.sqlState)
        }
    }

    @Test
    @DisplayName("Aynı talep ikinci bir eşleşmeye yazılamaz (UNIQUE)")
    fun requestCannotBeMatchedTwice() {
        val ds = newDb()
        ds.withConnection { c ->
            val request = c.insertEntry("pickup_requests", DevData.studentA, DevData.carrierA)
            val offer1 = c.insertEntry("help_offers", DevData.studentB, DevData.carrierA)
            val offer2 = c.insertEntry("help_offers", DevData.studentC, DevData.carrierA)
            c.insertMatch(request, offer1, DevData.carrierA, DevData.studentA, DevData.studentB)
            expectSqlState("23505") {
                c.insertMatch(request, offer2, DevData.carrierA, DevData.studentA, DevData.studentC)
            }
        }
    }

    @Test
    @DisplayName("Öğrenci kendi teklifiyle eşleştirilemez (CHECK)")
    fun selfMatchIsRejected() {
        val ds = newDb()
        ds.withConnection { c ->
            val request = c.insertEntry("pickup_requests", DevData.studentA, DevData.carrierA)
            val offer = c.insertEntry("help_offers", DevData.studentA, DevData.carrierA)
            expectSqlState("23514") {
                c.insertMatch(request, offer, DevData.carrierA, DevData.studentA, DevData.studentA)
            }
        }
    }

    @Test
    @DisplayName("Firmaları farklı olan talep ve teklif eşleştirilemez (bileşik yabancı anahtar)")
    fun carrierMismatchIsRejected() {
        val ds = newDb()
        ds.withConnection { c ->
            val request = c.insertEntry("pickup_requests", DevData.studentA, DevData.carrierA)
            val offer = c.insertEntry("help_offers", DevData.studentB, DevData.carrierB)
            expectSqlState("23503") {
                c.insertMatch(request, offer, DevData.carrierA, DevData.studentA, DevData.studentB)
            }
        }
    }

    @Test
    @DisplayName("Tanımsız durum değeri yazılamaz (CHECK)")
    fun unknownStatusIsRejected() {
        val ds = newDb()
        ds.withConnection { c ->
            expectSqlState("23514") {
                c.prepareStatement(
                    "INSERT INTO pickup_requests (student_id, carrier_id, status) VALUES (?, ?, 'BILINMEYEN')",
                ).use { it.setObject(1, DevData.studentA); it.setObject(2, DevData.carrierA); it.executeUpdate() }
            }
        }
    }
}
