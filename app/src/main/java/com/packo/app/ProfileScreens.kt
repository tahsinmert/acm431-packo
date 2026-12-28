package com.packo.app

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
 * Veriler LocalAccount'tan gelir; önizlemede tasarımdaki örnek değerler görünür.
 */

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
    val account = LocalAccount.current
    val me = account?.profile
    val name = if (account == null) "Msjus" else me?.let { "${it.firstName} ${it.lastName}" }.orEmpty()
    val mail = if (account == null) "msjus@std.yeditepe.edu.tr" else me?.email.orEmpty()
    val credits = if (account == null) "2/3 credits" else account.standing?.let { "${it.credits}/${it.maxCredits} credits" }

    Label("My Profile", 20, 96, 372, 32, center = true)

    Box(area(39, 178, 64, 64).background(Soft, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1), color = Blue, fontSize = (26 * scale).sp, fontWeight = FontWeight.ExtraBold, fontFamily = Inter)
    }
    Label(name, 123, 182, 260, 20, OnPage, FontWeight.SemiBold)
    Label(mail, 123, 206, 260, 13, OnPageSoft, FontWeight.Normal)
    Label("Student no. ${studentNumber ?: "20230123"}", 123, 223, 260, 13, OnPageSoft, FontWeight.Normal)

    Box(card(24, 309, 364, 207, radius = 16, shadow = true))
    ListRow(R.drawable.profile_shield, "Trust & Credits", 24, 310, 364, 49, badge = credits) {
        navigate(Screen.Standing)
    }
    ListRow(R.drawable.profile_help, "Help Center", 24, 359, 364, 49) { navigate(Screen.Help) }
    ListRow(R.drawable.profile_list, "Parcel History", 24, 409, 364, 49) {
        navigate(Screen.ParcelHistory)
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
    val account = LocalAccount.current
    val me = account?.profile
    var sample by rememberSaveable { mutableStateOf(false) }
    val notifications = if (account == null) sample else me?.notifications == true
    val phone = if (account == null) "+905492164875" else me?.phone ?: "Add"
    var sampleDorm by rememberSaveable { mutableStateOf("Kuzey 2 Kız Yurdu Banko") }
    var choosingDorm by remember { mutableStateOf(false) }
    val dorm = (if (account == null) sampleDorm else me?.dorm)?.let { if (it.length > 13) it.take(12) + ".." else it } ?: "Add"
    // Düzenlenen alanın JSON adı; null ise pencere kapalı.
    var editing by remember { mutableStateOf<String?>(null) }

    Label("App Settings", 20, 96, 372, 30, center = true)
    Box(card(46, 269, 318, 300))

    Label("Notifications", 80, 300, 130, 14)
    // Dokunma alanı görünen anahtardan büyük.
    Box(area(200, 290, 56, 38).toggleable(notifications, role = Role.Switch) {
        if (account == null) sample = it
        else account.update(org.json.JSONObject().put("notificationsEnabled", it))
    })
    Box(area(207, 298, 42, 21).background(if (notifications) Soft else Track, CircleShape))
    val knob by animateFloatAsState(if (notifications) 232f else 208f, tween(300, easing = EaseOut), label = "switch")
    Box(area(knob, 299, 18, 18).background(Blue, CircleShape))

    Label("Phone Number", 80, 370, 130, 14)
    Label(phone, 210, 372, 130, 16, Blue, FontWeight.Light)
    if (account != null) Box(area(200, 362, 150, 38).clickable(role = Role.Button) { editing = "phone" })

    Label("My Dorm", 80, 426, 130, 14)
    Label(dorm, 205, 426, 110, 16, Blue, FontWeight.Light)
    Box(area(200, 418, 150, 38).clickable(role = Role.Button) { choosingDorm = true }) {
        DropdownMenu(choosingDorm, onDismissRequest = { choosingDorm = false }, containerColor = Surface) {
            Places.forEach { place ->
                DropdownMenuItem(text = { Text(place, color = Blue) }, onClick = {
                    choosingDorm = false
                    if (account == null) sampleDorm = place
                    else account.update(org.json.JSONObject().put("dorm", place))
                })
            }
        }
    }
    Image(painterResource(R.drawable.faq_chevron), null, area(317, 432, 15, 10))

    Box(area(62, 470, 286, 40).clickable(role = Role.Button) { navigate(Screen.ParcelHistory) })
    Label("Parcel History", 80, 480, 140, 14)
    Image(painterResource(R.drawable.faq_chevron), null, area(317, 489, 15, 10).rotate(-90f))

    Box(area(141, 735, 130, 58).clickable(role = Role.Button) { navigate(Screen.Profile) },
        contentAlignment = Alignment.Center) {
        Text("Go Back.", color = Blue, fontSize = (15 * scale).sp, fontWeight = FontWeight.Bold)
    }

    Navigation(navigate, notice, active = 3)

    editing?.let { field ->
        var value by remember(field) { mutableStateOf((if (field == "phone") me?.phone else me?.dorm).orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (field == "phone") "Phone Number" else "My Dorm") },
            text = { OutlinedTextField(value, { value = it.take(if (field == "phone") 20 else 80) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (value.isNotBlank()) account?.update(org.json.JSONObject().put(field, value.trim()))
                    editing = null
                }) { Text("Save") }
            },
        )
    }
}
