package com.packo.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * ÜYE 4 — Buluşma, QR ile teslim (Figma: "Waiting Meeting Request", "Request Meeting",
 * "Meeting Request", "Request Change", "Meeting Confirmed", "Your Meeting is in 30 Min",
 * "Show / Scan the QR Code", "Package Received / Delivered").
 *
 * Yalnızca arayüz: buluşma bilgisi telefonda tutulur, QR kod tasarımdaki sabit
 * görseldir ve okunmaz. Backend bağlanınca çağrılar düğmelere eklenecek.
 */

/** Buluşma önerisi; başlangıç değerleri tasarımdaki örnek. */
data class MeetingPlan(
    val place: String = "Kuzey 1 Kız Yurdu",
    val date: String = "Pick Up Day",
    val time: String = "21:00",
)

private val Places = listOf(
    "Kuzey 1 Kız Yurdu Banko",
    "Kuzey 2 Kız Yurdu Banko",
    "Meydan Kız Yurdu Banko",
    "Alt Güney Kız Yurdu Banko",
    "Erkek Yurdu Banko",
)
private val Dates = listOf("Pick Up Day", "1 day after pick up", "2 days after pick up")

private val Hint = Color(0x80597FF3)

@Composable
internal fun Frame.WaitMeeting(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Waiting Meeting Request")
    Body("Msjus is creating a meeting request.", 175)
    Body("We’ll notify you once they’ve created a request!", 203)
    Box(card(48, 261, 316, 210))
    Checklist(listOf(
        "You’ve shared the package details." to true,
        "The package is being collected." to true,
        "View and confirm pick up photo." to true,
        "Wait for meeting request." to false,
    ), top = 300, left = 68)
    WaitingHeart()
    TapAnywhere { navigate(Screen.MeetingRequest) }
    Navigation(navigate, notice, active = 1)
}

/** Açılır listeli ya da dokununca kendi penceresini açan seçim kutusu. */
@Composable
private fun Frame.Choice(
    x: Int, y: Int, width: Int, height: Int,
    value: String, hint: String,
    options: List<String>? = null,
    open: () -> Unit = {},
    pick: (String) -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    Box(card(x, y, width, height, shadow = true).clickable(role = Role.DropdownList) {
        if (options == null) open() else expanded = true
    }) {
        Row(Modifier.fillMaxSize().padding(start = (13 * scale).dp, end = (15 * scale).dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(value.ifEmpty { hint }, Modifier.weight(1f), color = if (value.isEmpty()) Hint else Blue,
                fontSize = (16 * scale).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, letterSpacing = 0.sp)
            Image(painterResource(R.drawable.icon_chevron_down), null, Modifier.size((21 * scale).dp))
        }
        if (options != null) {
            DropdownMenu(expanded, onDismissRequest = { expanded = false },
                modifier = Modifier.width((width * scale).dp), containerColor = Color.White,
                shape = RoundedCornerShape(13.dp)) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = {
                        pick(option)
                        expanded = false
                    })
                }
            }
        }
    }
}

/** Figma'daki "HH : MM" saat penceresi (24 saat biçimi). */
@Composable
private fun TimeDialog(onDismiss: () -> Unit, onTime: (String) -> Unit) {
    var hour by remember { mutableStateOf("") }
    var minute by remember { mutableStateOf("") }
    val valid = hour.toIntOrNull() in 0..23 && minute.toIntOrNull() in 0..59
    val box: @Composable (String, String, (String) -> Unit) -> Unit = { value, hint, update ->
        BasicTextField(
            value, { text -> update(text.filter { it.isDigit() }.take(2)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = Blue, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center),
            modifier = Modifier.width(72.dp).background(Color(0xFFEDF1FE), RoundedCornerShape(10.dp))
                .padding(vertical = 10.dp),
            decorationBox = { input ->
                Box(contentAlignment = Alignment.Center) {
                    if (value.isEmpty()) Text(hint, color = Blue, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    input()
                }
            },
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = null,
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    box(hour, "HH") { hour = it }
                    Text("  :  ", color = Blue, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    box(minute, "MM") { minute = it }
                }
                Spacer(Modifier.height(10.dp))
                Text("24 hour format (e.g. 15:30)", color = Color(0x66000000), fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onTime("%02d:%02d".format(hour.toInt(), minute.toInt()))
            }) { Text("Confirm", fontWeight = FontWeight.Bold) }
        },
    )
}

@Composable
internal fun Frame.RequestMeeting(
    send: (MeetingPlan) -> Unit,
    navigate: (Screen) -> Unit,
    notice: (String) -> Unit,
) {
    var place by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var pickTime by remember { mutableStateOf(false) }

    Heading("Request Meeting", y = 84, size = 43)
    Label("Choose where and when to meet your match.", 16, 150, 380, 15, Color(0x80000000),
        FontWeight.Medium, center = true)
    Label("Meeting Place", 54, 234, 300, 20, weight = FontWeight.SemiBold)
    Choice(54, 262, 304, 68, place, "Select a location", Places) { place = it }
    Label("Date", 53, 343, 300, 20, weight = FontWeight.SemiBold)
    Choice(54, 371, 304, 68, date, "Select a date", Dates) { date = it }
    Label("Time", 52, 452, 300, 20, weight = FontWeight.SemiBold)
    Choice(53, 480, 304, 68, time, "Select a Time", open = { pickTime = true })

    val shape = RoundedCornerShape((13 * scale).dp)
    Box(area(54, 574, 304, 83).background(Color(0x335A7FF3), shape))
    Icon(R.drawable.icon_info, 65, 603, 24)
    Label("Your match can accept your meeting\nrequest or suggest a different time or\nlocation.",
        101, 592, 260, 14, Color(0x66000000), FontWeight.Normal)

    Solid("Send Request", 748, x = 77, width = 259) {
        if (place.isEmpty() || date.isEmpty() || time.isEmpty()) notice("Select a place, date and time.")
        else send(MeetingPlan(place, date, time))
    }
    Navigation(navigate, notice, active = 1)
    if (pickTime) TimeDialog({ pickTime = false }) {
        time = it
        pickTime = false
    }
}

@Composable
internal fun Frame.RequestChange(
    send: (MeetingPlan) -> Unit,
    current: MeetingPlan,
    navigate: (Screen) -> Unit,
    notice: (String) -> Unit,
) {
    var time by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pickTime by remember { mutableStateOf(false) }

    Heading("Request Change")
    Choice(76, 261, 260, 57, time, "Time", open = { pickTime = true })
    Choice(76, 343, 260, 57, place, "Meeting Place", Places) { place = it }
    Choice(76, 425, 260, 57, date, "Date", Dates) { date = it }
    Field("Notes", 507, note, x = 76, width = 260, hint = "Notes (e.g. I’ll be five minutes late)",
        hintColor = Hint, shadow = true, hintSize = 14) { note = it.take(200) }
    Solid("Send Request", 707) {
        if (time.isEmpty() && place.isEmpty() && date.isEmpty() && note.isBlank()) {
            notice("Change at least one detail.")
        } else {
            send(MeetingPlan(place.ifEmpty { current.place }, date.ifEmpty { current.date },
                time.ifEmpty { current.time }))
        }
    }
    Navigation(navigate, notice, active = 1)
    if (pickTime) TimeDialog({ pickTime = false }) {
        time = it
        pickTime = false
    }
}

/** Buluşma yeri, günü ve saatini gösteren kart. */
@Composable
private fun Frame.PlanCard(plan: MeetingPlan, y: Int, firstRow: Int) {
    Box(card(48, y, 316, 232))
    listOf(
        R.drawable.icon_location to plan.place,
        R.drawable.icon_calendar to plan.date,
        R.drawable.icon_clock to plan.time,
    ).forEachIndexed { index, (icon, value) ->
        val center = firstRow + index * 62
        Image(painterResource(icon), null, area(67, center - 13, 26, 26), contentScale = ContentScale.Fit)
        Label(value, 118, center - 12, 240, 20, Color.Black, FontWeight.Light)
    }
}

@Composable
internal fun Frame.MeetingRequest(plan: MeetingPlan, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Meeting Request")
    Label("Meeting request from Msjus", 16, 152, 380, 16, Color.Black, FontWeight.Light, center = true)
    PlanCard(plan, 261, firstRow = 314)
    Solid("Accept", 636) { navigate(Screen.MeetingConfirmed) }
    Outline("Request Change", 707) { navigate(Screen.RequestChange) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.MeetingConfirmed(plan: MeetingPlan, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Meeting Confirmed", y = 97)
    PlanCard(plan, 298, firstRow = 343)
    Solid("Continue", 618) { navigate(Screen.MeetingSoon) }
    Outline("Request Change", 702) { navigate(Screen.RequestChange) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.MeetingSoon(arrived: () -> Unit, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Your Meeting is in\n30 Minutes")
    Solid("I’m at the meet up point", 294, action = arrived)
    Solid("I can’t make it", 412, fill = Coral, shadow = true) { navigate(Screen.RequestChange) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.ShowQr(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Show the QR Code", y = 95)
    Body("Let the other person scan the QR Code\nto receive their package.", 155)
    Box(card(48, 258, 316, 302))
    Art(R.drawable.qr_code, 86, 289, 240, 240)
    Solid("Confirm", 618) { navigate(Screen.PackageDelivered) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.ScanQr(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Scan the QR Code")
    Body("Let the other person to scan the QR Code\nto receive their package.", 149)
    PhotoBox(65, 261, 281, 298, null as Bitmap?)
    Solid("Confirm", 707) { navigate(Screen.PackageReceived) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.PackageReceived(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Package Received")
    Art(R.drawable.received_mascots, 0, 239, 412, 314)
    Solid("Done", 707) { navigate(Screen.Menu) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.PackageDelivered(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Package Delivered", y = 61)
    Art(R.drawable.delivered_mascots, 0, 268, 412, 205)
    Label("Another successful handover!", 16, 521, 380, 24, Color.Black, center = true)
    Label("Campus life is easier when we help each other", 16, 561, 380, 15, Color(0x80000000),
        FontWeight.Medium, center = true)
    Solid("Done", 740, x = 77, width = 259) { navigate(Screen.Menu) }
    Navigation(navigate, notice, active = 1)
}
