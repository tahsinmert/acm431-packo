package com.kargoroo.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * ÜYE 1 — Profil ve uygulama ayarları (Figma: "My Profile" ve "app settings").
 *
 * Backend'de profil bilgisi yok: yalnızca oturumdaki öğrenci numarası gerçek.
 * Kredi sayısı tasarımdaki örnek değer, bildirim anahtarı henüz bir yere kaydedilmiyor.
 */

private val Muted = Color(0xFF6B6C72)
private val Divider = Color(0xFFE6E8F5)
private val Soft = Color(0xFFE3E9FF)
private val Logout = Color(0xFFE5737A)

private enum class RowIcon { Shield, Help, List, Gear, Exit }

@Composable
internal fun Frame.Profile(
    studentNumber: String?,
    navigate: (Screen) -> Unit,
    logout: () -> Unit,
    notice: (String) -> Unit,
) {
    Label("My Profile", 20, 97, 372, 30, center = true)

    Box(area(39, 176, 64, 64).background(Soft, CircleShape), contentAlignment = Alignment.Center) {
        Text("S", color = Blue, fontSize = (26 * scale).sp, fontWeight = FontWeight.Bold)
    }
    Label("Student", 123, 184, 260, 18, Color.Black, FontWeight.SemiBold)
    Label("Student no. ${studentNumber ?: "-"}", 123, 211, 260, 13, Muted, FontWeight.Normal)

    Box(card(24, 309, 364, 201))
    ProfileRow(310, RowIcon.Shield, "Trust & Credits", badge = "2/3 credits") {
        notice("Trust & Credits is not available yet.")
    }
    ProfileRow(360, RowIcon.Help, "Help Center") { notice("Help Center is not available yet.") }
    ProfileRow(410, RowIcon.List, "Parcel History") { notice("Parcel history is not available yet.") }
    ProfileRow(460, RowIcon.Gear, "App Settings", last = true) { navigate(Screen.Settings) }

    Box(card(24, 538, 364, 50))
    ProfileRow(539, RowIcon.Exit, "Log Out", color = Logout, last = true, chevron = false, action = logout)

    Navigation(navigate, notice, active = 3)
}

@Composable
private fun Frame.ProfileRow(
    y: Int,
    icon: RowIcon,
    title: String,
    color: Color = Color.Black,
    badge: String? = null,
    last: Boolean = false,
    chevron: Boolean = true,
    action: () -> Unit,
) {
    Box(area(25, y, 362, 48).clickable(role = Role.Button, onClick = action))
    Glyph(icon, 41, y + 14, if (icon == RowIcon.Exit) Logout else Blue)
    Label(title, 75, y + 15, 200, 14, color, FontWeight.Normal)
    if (badge != null) {
        Box(area(266, y + 13, 84, 24).background(Soft, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Text(badge, color = Blue, fontSize = (12 * scale).sp, fontWeight = FontWeight.SemiBold)
        }
    }
    if (chevron) Label("›", 362, y + 9, 16, 22, Muted, FontWeight.Normal)
    if (!last) Box(area(25, y + 49, 362, 1).background(Divider))
}

@Composable
private fun Frame.Glyph(icon: RowIcon, x: Int, y: Int, color: Color) {
    if (icon == RowIcon.Help) {
        Image(painterResource(R.drawable.nav_help), null, area(x, y, 21, 21), colorFilter = ColorFilter.tint(color))
        return
    }
    Canvas(area(x, y, 21, 21)) {
        val u = size.width / 20
        val line = Stroke(width = 1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(vararg points: Pair<Float, Float>, close: Boolean = false) {
            val p = Path()
            points.forEachIndexed { i, (px, py) -> if (i == 0) p.moveTo(px * u, py * u) else p.lineTo(px * u, py * u) }
            if (close) p.close()
            drawPath(p, color, style = line)
        }
        when (icon) {
            RowIcon.Shield -> {
                path(10f to 1.5f, 17f to 4f, 17f to 10f, 10f to 18.5f, 3f to 10f, 3f to 4f, close = true)
                path(7f to 9.5f, 9.3f to 11.8f, 13.3f to 7.6f)
            }
            RowIcon.List -> listOf(4.5f, 10f, 15.5f).forEach {
                drawCircle(color, 1.1f * u, Offset(3f * u, it * u))
                path(7f to it, 18f to it)
            }
            RowIcon.Gear -> {
                drawCircle(color, 3f * u, Offset(10f * u, 10f * u), style = line)
                drawCircle(color, 6.5f * u, Offset(10f * u, 10f * u), style = line)
                repeat(8) { i ->
                    val a = Math.PI * i / 4
                    val c = kotlin.math.cos(a).toFloat()
                    val s = kotlin.math.sin(a).toFloat()
                    path(10f + 6.5f * c to 10f + 6.5f * s, 10f + 9f * c to 10f + 9f * s)
                }
            }
            RowIcon.Exit -> {
                path(8f to 2.5f, 3f to 2.5f, 3f to 17.5f, 8f to 17.5f)
                path(8f to 10f, 17.5f to 10f)
                path(13.5f to 6f, 17.5f to 10f, 13.5f to 14f)
            }
            RowIcon.Help -> Unit
        }
    }
}

@Composable
internal fun Frame.Settings(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var notifications by rememberSaveable { mutableStateOf(true) }

    Label("App Settings", 20, 96, 372, 30, center = true)
    Box(card(46, 269, 318, 300))

    Label("Notifications", 80, 300, 130, 16, Color.Black, FontWeight.Medium)
    Box(area(290, 294, 52, 32), contentAlignment = Alignment.Center) {
        Switch(notifications, { notifications = it },
            colors = SwitchDefaults.colors(checkedTrackColor = Blue))
    }
    Box(area(62, 342, 286, 1).background(Divider))

    Label("Phone Number", 80, 370, 130, 16, Color.Black, FontWeight.Medium)
    Label("Not set", 250, 372, 90, 15, Muted, FontWeight.Normal)

    Label("My Dorm", 80, 426, 130, 16, Color.Black, FontWeight.Medium)
    Label("Not set", 250, 426, 90, 15, Muted, FontWeight.Normal)

    Box(area(62, 468, 286, 36).clickable(role = Role.Button) { notice("Parcel history is not available yet.") })
    Label("Parcel History", 80, 480, 140, 16, Color.Black, FontWeight.Medium)
    Label("›", 318, 474, 20, 22, Muted, FontWeight.Normal)

    Box(area(141, 735, 128, 58).clickable(role = Role.Button) { navigate(Screen.Profile) }
        .border(0.5.dp, Blue, RoundedCornerShape((13 * scale).dp)), contentAlignment = Alignment.Center) {
        Text("Go Back.", color = Blue, fontSize = (15 * scale).sp, fontWeight = FontWeight.SemiBold)
    }

    Navigation(navigate, notice, active = 3)
}
