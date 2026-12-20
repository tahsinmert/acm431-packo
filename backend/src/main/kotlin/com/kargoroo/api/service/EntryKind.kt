package com.kargoroo.api.service

/*
 * ÜYE 2 — Talep mi teklif mi?
 *
 * Talep (pickup_requests) ve teklif (help_offers) kodda aynı adımlardan geçer.
 * Farklı olan tek şey tablo adı ve eşleşme tablosundaki sütun adıdır. Bu enum
 * o farkı tek yerde toplar.
 *
 * Not: Buradaki metinler SQL içine yazıldığı için sadece sabit değerlerdir;
 * kullanıcıdan gelen hiçbir şey tablo adı olarak kullanılmaz (SQL injection yok).
 */
enum class EntryKind(val table: String, val matchColumn: String, val operation: String) {
    REQUEST("pickup_requests", "request_id", "CREATE_PICKUP_REQUEST"),
    OFFER("help_offers", "offer_id", "CREATE_HELP_OFFER");

    /** Eşleşeceği karşı taraf. Talep için teklif, teklif için talep. */
    fun opposite(): EntryKind = if (this == REQUEST) OFFER else REQUEST
}
