package com.packo.api.security

import com.auth0.jwk.JwkProvider
import com.auth0.jwk.JwkProviderBuilder
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import java.net.URI
import java.security.interfaces.RSAPublicKey

/*
 * ÜYE 1: üniversite girişi. Uygulama PKCE ile aldığı id_token'ı gönderir,
 * sunucu imzayı, issuer'ı, audience'ı ve süreyi doğrular.
 */
class OidcVerifier(
    private val issuer: String,
    private val audience: String,
    private val keys: JwkProvider,
) {
    data class Identity(val subject: String, val email: String)

    constructor(issuer: String, audience: String, jwksUrl: String) :
        this(issuer, audience, JwkProviderBuilder(URI(jwksUrl).toURL()).cached(true).rateLimited(true).build())

    /** Geçersiz token için null döner. */
    fun verify(idToken: String): Identity? = runCatching {
        val key = keys.get(JWT.decode(idToken).keyId).publicKey as RSAPublicKey
        val jwt = JWT.require(Algorithm.RSA256(key, null))
            .withIssuer(issuer)
            .withAudience(audience)
            .withClaimPresence("exp")
            .build()
            .verify(idToken)
        val email = jwt.getClaim("email").asString()
        if (jwt.subject == null || email == null || jwt.getClaim("email_verified").asBoolean() != true) null
        else Identity(jwt.subject, email)
    }.getOrNull()
}
