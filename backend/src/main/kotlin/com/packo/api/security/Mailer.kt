package com.packo.api.security

/*
 * ÜYE 1: doğrulama ve parola kodlarını gönderen parça. Henüz bir e-posta
 * sağlayıcısı seçilmedi. Seçilince bu arayüz uygulanıp module()'e verilir.
 * Kodlar güvenlik gereği loglara yazılmaz.
 */
fun interface Mailer {
    fun send(to: String, subject: String, body: String)
}
