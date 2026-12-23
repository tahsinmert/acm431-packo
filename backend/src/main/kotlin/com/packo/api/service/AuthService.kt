package com.packo.api.service

import com.packo.api.db.Database
import com.packo.api.db.select
import com.packo.api.db.update
import com.packo.api.http.*
import com.packo.api.security.Mailer
import com.packo.api.security.OidcVerifier
import com.packo.api.security.PasswordHasher
import com.packo.api.security.TokenService
import io.ktor.http.HttpStatusCode
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.util.Base64
import java.util.UUID

/* ÜYE 1: hesap işlemleri. Kodlar ve yenileme token'ları yalnızca hash olarak saklanır. */
class AuthService(
    private val db: Database,
    private val tokens: TokenService,
    private val devMode: Boolean,
    private val emailDomain: String,
    private val mailer: Mailer?,
    private val oidc: OidcVerifier?,
) {
    private val random = SecureRandom()
    private val dummyHash = PasswordHasher.hash(UUID.randomUUID().toString())

    fun register(r: RegisterRequest): CodeSent {
        requireMail()
        val number = text(r.studentNumber, 20)
        val email = text(r.email, 200).lowercase()
        if (!email.endsWith("@$emailDomain")) throw invalidRequest()
        checkPassword(r.password)
        val hash = PasswordHasher.hash(r.password)
        val code = db.tx { c ->
            // Doğrulanana kadar is_eligible=false: talep veya teklif açılamaz.
            val id = c.select(
                "INSERT INTO students (student_number, university_email, first_name, last_name, password_hash) " +
                    "VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING RETURNING id",
                number, email, text(r.firstName, 60), text(r.lastName, 60), hash,
            ) { it.getObject(1, UUID::class.java) }.firstOrNull()
                ?: throw ApiException(HttpStatusCode.Conflict, ErrorCodes.ACCOUNT_EXISTS)
            newCode(c, id, "VERIFY")
        }
        return send(email, code)
    }

    fun verify(r: CodeRequest): Session {
        val id = consume(r.email, "VERIFY", r.code)
        return db.tx { c ->
            c.update("UPDATE students SET is_eligible = true WHERE id = ?", id)
            session(c, id)
        }
    }

    fun login(r: LoginRequest): Session {
        val student = db.tx { c ->
            c.select("SELECT id, password_hash FROM students WHERE student_number = ?", r.studentNumber) {
                it.getObject(1, UUID::class.java) to it.getString(2)
            }.firstOrNull()
        }
        // Olmayan hesapta da aynı süre harcanır.
        val ok = PasswordHasher.verify(r.password, student?.second ?: dummyHash)
        if (student == null || !ok) unauthorized()
        return db.tx { c -> session(c, student.first) }
    }

    /** Yenileme token'ı tek kullanımlıktır: eskisi silinir, yenisi verilir. */
    fun refresh(token: String): Session = db.tx { c ->
        val id = c.select(
            "DELETE FROM refresh_tokens WHERE token_hash = ? AND expires_at > now() RETURNING student_id",
            sha(token),
        ) { it.getObject(1, UUID::class.java) }.firstOrNull() ?: unauthorized()
        session(c, id)
    }

    fun logout(token: String) {
        db.tx { it.update("DELETE FROM refresh_tokens WHERE token_hash = ?", sha(token)) }
    }

    /** Hesap olsa da olmasa da aynı yanıt: e-posta adresleri tahmin edilemez. */
    fun forgot(email: String): CodeSent {
        requireMail()
        val address = email.trim().lowercase()
        val code = db.tx { c -> studentByEmail(c, address)?.let { newCode(c, it, "RESET") } }
        return if (code == null) CodeSent() else send(address, code)
    }

    fun reset(r: ResetRequest) {
        checkPassword(r.newPassword)
        val id = consume(r.email, "RESET", r.code)
        val hash = PasswordHasher.hash(r.newPassword)
        db.tx { c ->
            c.update("UPDATE students SET password_hash = ?, updated_at = now() WHERE id = ?", hash, id)
            c.update("DELETE FROM refresh_tokens WHERE student_id = ?", id)
        }
    }

    fun oidc(idToken: String): Session {
        val verifier = oidc ?: throw ApiException(HttpStatusCode.ServiceUnavailable, ErrorCodes.OIDC_UNAVAILABLE)
        val identity = verifier.verify(idToken) ?: unauthorized()
        return db.tx { c ->
            val id = c.select("SELECT id FROM students WHERE external_subject = ?", identity.subject) {
                it.getObject(1, UUID::class.java)
            }.firstOrNull()
                // İlk giriş: aynı e-postalı hesaba bağlanır. Başka kimliğe bağlı hesap devralınamaz.
                ?: c.select(
                    "UPDATE students SET external_subject = ?, is_eligible = true " +
                        "WHERE university_email = ?::citext AND external_subject IS NULL RETURNING id",
                    identity.subject, identity.email,
                ) { it.getObject(1, UUID::class.java) }.firstOrNull()
                ?: throw ApiException(HttpStatusCode.Forbidden, ErrorCodes.STUDENT_NOT_ELIGIBLE)
            session(c, id)
        }
    }

    private fun session(c: Connection, id: UUID): Session {
        val refresh = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(32).also(random::nextBytes))
        c.update("DELETE FROM refresh_tokens WHERE student_id = ? AND expires_at <= now()", id)
        c.update(
            "INSERT INTO refresh_tokens VALUES (?, ?, now() + interval '30 days')",
            sha(refresh), id,
        )
        return Session(tokens.issue(id), refresh, tokens.ttlSeconds)
    }

    private fun studentByEmail(c: Connection, email: String): UUID? =
        c.select("SELECT id FROM students WHERE university_email = ?::citext", email.trim()) {
            it.getObject(1, UUID::class.java)
        }.firstOrNull()

    private fun newCode(c: Connection, id: UUID, purpose: String): String {
        val code = "%06d".format(random.nextInt(1_000_000))
        c.update(
            "INSERT INTO email_codes (student_id, purpose, code_hash, expires_at) " +
                "VALUES (?, ?, ?, now() + interval '15 minutes') ON CONFLICT (student_id, purpose) " +
                "DO UPDATE SET code_hash = EXCLUDED.code_hash, attempts = 0, expires_at = EXCLUDED.expires_at",
            id, purpose, sha(code),
        )
        return code
    }

    /** Kodu doğrular. Deneme sayısı ayrı transaction'da artar ki hata olunca geri alınmasın. */
    private fun consume(email: String, purpose: String, code: String): UUID {
        val id = db.tx { c ->
            val id = studentByEmail(c, email) ?: return@tx null
            val stored = c.select(
                "UPDATE email_codes SET attempts = attempts + 1 WHERE student_id = ? AND purpose = ? " +
                    "AND attempts < 5 AND expires_at > now() RETURNING code_hash",
                id, purpose,
            ) { it.getString(1) }.firstOrNull()
            if (stored != sha(code)) return@tx null
            c.update("DELETE FROM email_codes WHERE student_id = ? AND purpose = ?", id, purpose)
            id
        }
        return id ?: throw ApiException(HttpStatusCode.BadRequest, ErrorCodes.INVALID_CODE)
    }

    private fun requireMail() {
        if (mailer == null && !devMode) {
            throw ApiException(HttpStatusCode.ServiceUnavailable, ErrorCodes.MAIL_UNAVAILABLE)
        }
    }

    private fun send(email: String, code: String): CodeSent {
        mailer?.send(email, "Packo code", "Your Packo code is $code. It expires in 15 minutes.")
        return CodeSent(if (mailer == null && devMode) code else null)
    }

    private fun checkPassword(password: String) {
        if (password.length !in 8..128) throw invalidRequest()
    }

    private fun unauthorized(): Nothing = throw ApiException(HttpStatusCode.Unauthorized, ErrorCodes.UNAUTHORIZED)

    private fun sha(value: String): String =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(value.toByteArray()))
}
