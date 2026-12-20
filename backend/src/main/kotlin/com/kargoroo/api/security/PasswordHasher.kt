package com.kargoroo.api.security

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/*
 * ÜYE 1 — Parola saklama
 *
 * Parolayı düz metin olarak veritabanına koymak yanlış, çünkü veritabanı sızarsa
 * herkesin parolası görünür. Bunun yerine Argon2id ile hash'liyoruz. Her parolaya
 * rastgele bir "salt" ekleniyor, böylece iki öğrencinin parolası aynı olsa bile
 * hash'leri farklı çıkıyor.
 *
 * Parametreler (19 MB bellek, 2 tur) OWASP'ın önerdiği en düşük güvenli değerlerdir.
 * Kayıt biçimi: "argon2id$<salt>$<hash>" (ikisi de Base64).
 */
object PasswordHasher {
    private const val MEMORY_KB = 19_456
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private const val HASH_BYTES = 32
    private val random = SecureRandom()

    fun hash(password: String): String {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val hash = derive(password, salt)
        val b64 = Base64.getEncoder().withoutPadding()
        return "argon2id\$${b64.encodeToString(salt)}\$${b64.encodeToString(hash)}"
    }

    fun verify(password: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 3 || parts[0] != "argon2id") return false
        val salt = Base64.getDecoder().decode(parts[1])
        val expected = Base64.getDecoder().decode(parts[2])
        // isEqual sabit sürede karşılaştırır; sürenin kısalığına bakarak tahmin yapılamaz.
        return MessageDigest.isEqual(derive(password, salt), expected)
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withSalt(salt)
            .withMemoryAsKB(MEMORY_KB)
            .withIterations(ITERATIONS)
            .withParallelism(PARALLELISM)
            .build()
        val generator = Argon2BytesGenerator().apply { init(params) }
        val out = ByteArray(HASH_BYTES)
        generator.generateBytes(password.toByteArray(Charsets.UTF_8), out)
        return out
    }
}
