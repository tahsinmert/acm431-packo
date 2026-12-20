package com.kargoroo.api.db

import com.kargoroo.api.security.PasswordHasher
import java.util.UUID

/*
 * ÜYE 4 — Geliştirme verisi (seed)
 *
 * Teknik dokümandaki test verisi planı: 4 öğrenci, 3 firma.
 *   Öğrenci A -> talep sahibi            Firma A -> açık
 *   Öğrenci B -> yardım eden             Firma B -> açık
 *   Öğrenci C -> eşleşmeye dışarıdan     Firma C -> KAPALI (400 testi için)
 *             erişim testi
 *   Öğrenci D -> uygun değil (403 testi)
 *
 * Firma kimlikleri dokümandakilerle aynı. Tüm öğrenci bilgileri uydurmadır.
 * Her kayıt "ON CONFLICT DO NOTHING" ile eklenir; sunucu tekrar açılsa bile
 * aynı kayıtlar ikinci kez oluşmaz.
 */
object DevData {
    val carrierA: UUID = UUID.fromString("c632736d-a73e-4cd8-bd55-229eae59504b")
    val carrierB: UUID = UUID.fromString("01c46990-c111-4aa8-9edb-161a3d9688d8")
    val carrierC: UUID = UUID.fromString("4a964d40-608d-4b5f-b54a-d6a36ff504ec")

    val studentA: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000a1")
    val studentB: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000b2")
    val studentC: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000c3")
    val studentD: UUID = UUID.fromString("00000000-0000-4000-8000-0000000000d4")

    const val PASSWORD = "test1234"

    fun seed(db: Database) {
        db.tx { c ->
            c.update(
                "INSERT INTO carriers (id, name, is_enabled) VALUES (?, ?, true) ON CONFLICT DO NOTHING",
                carrierA, "Yurtiçi Kargo",
            )
            c.update(
                "INSERT INTO carriers (id, name, is_enabled) VALUES (?, ?, true) ON CONFLICT DO NOTHING",
                carrierB, "Aras Kargo",
            )
            c.update(
                "INSERT INTO carriers (id, name, is_enabled) VALUES (?, ?, false) ON CONFLICT DO NOTHING",
                carrierC, "Sürat Kargo",
            )

            student(c, studentA, "20260001", "ogrenci.a@example.edu", "Ayşe", "Test", eligible = true)
            student(c, studentB, "20260002", "ogrenci.b@example.edu", "Burak", "Test", eligible = true)
            student(c, studentC, "20260003", "ogrenci.c@example.edu", "Ceren", "Test", eligible = true)
            student(c, studentD, "20260004", "ogrenci.d@example.edu", "Deniz", "Test", eligible = false)
        }
    }

    private fun student(
        c: java.sql.Connection,
        id: UUID,
        number: String,
        email: String,
        first: String,
        last: String,
        eligible: Boolean,
    ) {
        c.update(
            """
            INSERT INTO students (id, student_number, university_email, first_name, last_name, password_hash, is_eligible)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT DO NOTHING
            """.trimIndent(),
            id, number, email, first, last, PasswordHasher.hash(PASSWORD), eligible,
        )
    }
}
