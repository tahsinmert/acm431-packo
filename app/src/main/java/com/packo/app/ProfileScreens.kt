package com.packo.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image

/*
 * ÜYE 1 — Profil ve uygulama ayarları (Figma: "My Profile" ve "app settings").
 *
 * Backend'de profil bilgisi yok: yalnızca oturumdaki öğrenci numarası gerçek.
 * Ad, e-posta, kredi, telefon ve yurt tasarımdaki örnek değerler.
 * Bildirim anahtarı henüz bir yere kaydedilmiyor.
 */

private val Muted = Color(0xFF6E6E73)
private val Ink = Color(0xFF1E1E1E)
private val RowDivider = Color(0xFFEEF1FD)
private val Soft = Color(0xFFE4EBFE)
private val Logout = Color(0xFFFF6868)
private val Track = Color(0xFFD9D9D9)

@Composable
internal fun Frame.Profile(
    studentNumber: String?,
    navigate: (Screen) -> Unit,
    logout: () -> Unit,
    notice: (String) -> Unit,
) {
    Label("My Profile", 20, 96, 372, 32, center = true)

    Box(area(39, 178, 64, 64).background(Soft, CircleShape), contentAlignment = Alignment.Center) {
        Text("M", color = Blue, fontSize = (26 * scale).sp, fontWeight = FontWeight.ExtraBold, fontFamily = Inter)
    }
    Label("Msjus", 123, 182, 260, 20, Ink, FontWeight.SemiBold)
    Label("msjus@std.yeditepe.edu.tr", 123, 206, 260, 13, Muted, FontWeight.Normal)
    Label("Student no. ${studentNumber ?: "20230123"}", 123, 223, 260, 13, Muted, FontWeight.Normal)

    Box(card(24, 309, 364, 207, radius = 16, shadow = true))
    ListRow(R.drawable.profile_shield, "Trust & Credits", 24, 310, 364, 49, badge = "2/3 credits") {
        notice("Trust & Credits is not available yet.")
    }
    ListRow(R.drawable.profile_help, "Help Center", 24, 359, 364, 49) { navigate(Screen.Help) }
    ListRow(R.drawable.profile_list, "Parcel History", 24, 409, 364, 49) {
        notice("Parcel history is not available yet.")
    }
    ListRow(R.drawable.profile_gear, "App Settings", 24, 459, 364, 48, divider = false) { navigate(Screen.Settings) }

    Box(card(24, 538, 364, 50, radius = 16))
    ListRow(R.drawable.profile_logout, "Log Out", 24, 539, 364, 48, color = Logout,
        divider = false, chevron = false, action = logout)

    Navigation(navigate, notice, active = 3)
}

/** Profil ve Yardım Merkezi kartlarındaki satır: ikon, başlık, isteğe bağlı etiket ve ok. */
@Composable
internal fun Frame.ListRow(
    icon: Int,
    title: String,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    color: Color = Ink,
    badge: String? = null,
    divider: Boolean = true,
    chevron: Boolean = true,
    iconTint: Color? = null,
    action: () -> Unit,
) {
    Row(area(x, y, width, height).clickable(role = Role.Button, onClick = action)
        .padding(horizontal = (17 * scale).dp),
        verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(icon), null, Modifier.size((22 * scale).dp),
            colorFilter = iconTint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it) })
        Spacer(Modifier.width((12 * scale).dp))
        Text(title, Modifier.weight(1f), color = color, fontSize = (15 * scale).sp,
            lineHeight = (19.5f * scale).sp, letterSpacing = 0.sp)
        if (badge != null) {
            Box(Modifier.background(Soft, RoundedCornerShape(50))
                .padding(horizontal = (12 * scale).dp, vertical = (5 * scale).dp)) {
                Text(badge, color = Blue, fontSize = (12 * scale).sp, lineHeight = (14 * scale).sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
            }
            Spacer(Modifier.width((8 * scale).dp))
        }
        if (chevron) Image(painterResource(R.drawable.chevron_right), null, Modifier.size((18 * scale).dp))
    }
    if (divider) Box(area(x + 1, y + height - 1, width - 2, 1).background(RowDivider))
}

@Composable
internal fun Frame.Settings(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var notifications by rememberSaveable { mutableStateOf(false) }

    Label("App Settings", 20, 96, 372, 30, center = true)
    Box(card(46, 269, 318, 300))

    Label("Notifications", 80, 300, 130, 14)
    // Dokunma alanı görünen anahtardan büyük.
    Box(area(200, 290, 56, 38).toggleable(notifications, role = Role.Switch) { notifications = it })
    Box(area(207, 298, 42, 21).background(if (notifications) Soft else Track, CircleShape))
    Box(area(if (notifications) 232 else 208, 299, 18, 18).background(Blue, CircleShape))

    Label("Phone Number", 80, 370, 130, 14)
    Label("+905492164875", 210, 372, 130, 16, Blue, FontWeight.Light)

    Label("My Dorm", 80, 426, 130, 14)
    Label("Kuzey 2 Kız..", 205, 426, 100, 16, Blue, FontWeight.Light)
    Image(painterResource(R.drawable.faq_chevron), null, area(317, 432, 15, 10))

    Box(area(62, 470, 286, 40).clickable(role = Role.Button) { notice("Parcel history is not available yet.") })
    Label("Parcel History", 80, 480, 140, 14)
    Image(painterResource(R.drawable.faq_chevron), null, area(317, 489, 15, 10).rotate(-90f))

    Box(area(141, 735, 130, 58).clickable(role = Role.Button) { navigate(Screen.Profile) },
        contentAlignment = Alignment.Center) {
        Text("Go Back.", color = Blue, fontSize = (15 * scale).sp, fontWeight = FontWeight.Bold)
    }

    Navigation(navigate, notice, active = 3)
}
