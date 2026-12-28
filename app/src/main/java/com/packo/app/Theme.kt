package com.packo.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/*
 * Figma'daki açık ve koyu tema renkleri. Koyu temada kartlar açık mavi kalır,
 * bu yüzden kart içindeki yazı renkleri değişmez.
 */
internal var darkMode by mutableStateOf(false)

/** Ekran arka planı. */
internal val Page: Color get() = if (darkMode) Color(0xFF262626) else Color(0xFFFFF9F9)
/** Kartlar, giriş kutuları ve ikincil düğmeler. */
internal val Surface: Color get() = if (darkMode) Color(0xFFEAEFFE) else Color.White
/** Doğrudan arka plana yazılan yazı. */
internal val OnPage: Color get() = if (darkMode) Color(0xFFEAEFFE) else Color.Black
/** Doğrudan arka plana yazılan ikincil yazı. */
internal val OnPageSoft: Color get() = if (darkMode) Color(0xFFC9CDD8) else Color(0xFF6E6E73)
