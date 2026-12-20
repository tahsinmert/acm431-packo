package com.kargoroo.api

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import java.sql.Connection
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

/*
 * ÜYE 4 — Test altyapısı
 *
 * Testler gerçek bir PostgreSQL ile çalışır. H2 gibi sahte bir veritabanı
 * kullanmadık, çünkü projenin asıl riski PostgreSQL'e özel kilitler
 * (FOR UPDATE, advisory lock) ve kısıtlar. Sahte veritabanı bunları aynı
 * şekilde uygulamaz, test geçse bile gerçekte hata olabilirdi.
 *
 * "Embedded PostgreSQL" Docker gerektirmeden gerçek PostgreSQL'i test sırasında
 * başlatır. Her test kendi boş veritabanını alır, testler birbirini etkilemez.
 */
object TestDatabase {
    private val server: EmbeddedPostgres by lazy {
        EmbeddedPostgres.builder().start().also { pg ->
            Runtime.getRuntime().addShutdownHook(Thread { pg.close() })
        }
    }
    private val counter = AtomicInteger()

    /** Boş, yeni bir veritabanı. Tabloları uygulama açılırken Flyway kurar. */
    fun fresh(): DataSource {
        val name = "test_${counter.incrementAndGet()}"
        server.postgresDatabase.connection.use { it.createStatement().execute("CREATE DATABASE $name") }
        return server.getDatabase("postgres", name)
    }
}

fun DataSource.count(sql: String): Long = connection.use { c ->
    c.createStatement().use { s -> s.executeQuery(sql).use { rs -> rs.next(); rs.getLong(1) } }
}

fun <T> DataSource.withConnection(block: (Connection) -> T): T = connection.use(block)

/** Testte ihtiyaç duyulan ek öğrenci. Uygun (is_eligible=true) bir öğrenci açar. */
fun DataSource.insertStudent(eligible: Boolean = true): UUID {
    val id = UUID.randomUUID()
    connection.use { c ->
        c.prepareStatement(
            "INSERT INTO students (id, student_number, university_email, first_name, last_name, is_eligible) VALUES (?, ?, ?, 'Test', 'Ogrenci', ?)",
        ).use { ps ->
            ps.setObject(1, id)
            ps.setString(2, "n-" + id.toString().take(8))
            ps.setString(3, id.toString().take(8) + "@example.edu")
            ps.setBoolean(4, eligible)
            ps.executeUpdate()
        }
    }
    return id
}
