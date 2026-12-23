package com.packo.app

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Şikâyet, itiraz ve kredi istisnası (Figma: "Report a Problem", "Report Status",
 * "Tell Your Side", "Credit Exception", "Appeal a Decision").
 *
 * Yalnızca arayüz: hiçbir form sunucuya gönderilmez ve düğmeler bunu söyler.
 * Ekrandaki şikâyet ve karar bilgileri tasarımdaki örnek içeriktir.
 */

private const val NotSent = "Nothing was sent: this form is not connected to the server yet."

/** "What happened?" seçeneklerinin sırası; Yardım Merkezi satırları da bunu kullanır. */
internal val ReportKinds = listOf("Damaged", "Wrong package", "Missing items", "Didn't show up", "Behaviour", "Other")

/** Kamerayı açan işlem; çekilen küçük resmi döndürür. */
@Composable
private fun rememberCamera(notice: (String) -> Unit, taken: (Bitmap) -> Unit): () -> Unit {
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
        if (it != null) taken(it)
    }
    return {
        try {
            camera.launch(null)
        } catch (e: ActivityNotFoundException) {
            notice("No camera app was found on this device.")
        }
    }
}

@Composable
internal fun Frame.Report(initialKind: Int, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var kind by remember { mutableStateOf(initialKind) }
    var pickup by remember { mutableStateOf("Aras Kargo · with Duru · 11 Dec") }
    var choosing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val addPhoto = rememberCamera(notice) { photo = it }

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Report a Problem", "Help Center › Report something")

    Section("Which pick-up?", 156)
    Box(card(26, 185, 360, 52).clickable(role = Role.DropdownList) { choosing = true }) {
        DropdownMenu(choosing, onDismissRequest = { choosing = false }, containerColor = Color.White) {
            listOf("Aras Kargo · with Duru · 11 Dec", "MNG Kargo · with Clara · 28 Oct").forEach {
                DropdownMenuItem(text = { Text(it) }, onClick = { pickup = it; choosing = false })
            }
        }
    }
    Txt(pickup, 43, 202, 300)
    Icon(R.drawable.icon_chevron_down, 351, 202, 18)

    Section("What happened?", 250)
    val places = listOf(
        Triple(26, 279, 87), Triple(120, 279, 127), Triple(26, 321, 115),
        Triple(149, 321, 121), Triple(26, 363, 92), Triple(126, 363, 64),
    )
    ReportKinds.forEachIndexed { index, name ->
        val (x, y, width) = places[index]
        Chip(name, x, y, width, kind == index) { kind = index }
    }

    Section("Describe it", 410)
    TextArea(439, 82, text, "The box was crushed on one corner…") { text = it }

    DashedBox(37, 530, 159, 72, addPhoto)
    photo?.let {
        Image(it.asImageBitmap(), "Added photo",
            area(40, 533, 153, 66).clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop)
    } ?: run {
        Icon(R.drawable.icon_camera_small, 106, 546, 22)
        Txt("Add photo", 37, 573, 159, 12, Blue, FontWeight.SemiBold, TextAlign.Center)
    }
    Fill(206, 531, 169, 70, Panel)
    Txt("Pick-up photo", 206, 551, 169, 12, weight = FontWeight.Bold, align = TextAlign.Center)
    Txt("attached for comparison", 206, 567, 169, 11, Muted, align = TextAlign.Center)

    Txt("You can report up to 24 hours after the handover.\nDuru will be asked for her side too.",
        26, 629, 360, 12, Muted, align = TextAlign.Center)

    Solid("Send Report", 721, x = 46) {
        if (text.isBlank()) notice("Describe what happened first.") else notice(NotSent)
    }
    TextAction("Cancel", 790, Red) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.ReportStatus(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Report Status", "Report #PK-2041 · Aras Kargo")
    Pill("Under review", 155, 228, 102, Panel, Blue)

    Box(card(24, 285, 364, 266, radius = 16, shadow = true))
    val steps = listOf(
        "Package collected" to "Duru photographed the package · 10 Dec",
        "Package handed over" to "QR scanned at Kuzey 1 · 11 Dec, 21:04",
        "Problem reported" to "Damaged box, 2 photos · 11 Dec, 21:30",
        "Students affair inspection" to "Duru has until 13 Dec, 21:30 to reply",
        "Decision" to "Within 5 working days",
    )
    steps.forEachIndexed { index, (title, detail) ->
        val y = 304 + index * 48
        val pending = Color(0xFFD6DEFC)
        if (index < steps.lastIndex) {
            Box(area(55, y + 26, 2, 22).background(if (index < 3) Blue else pending))
        }
        Box(area(43, y, 26, 26).then(
            if (index < 3) Modifier.background(Blue, CircleShape)
            else Modifier.border(2.dp, if (index == 3) Blue else pending, CircleShape)),
            contentAlignment = Alignment.Center) {
            if (index < 3) Text("✓", color = Color.White, fontSize = (13 * scale).sp,
                lineHeight = (15 * scale).sp, fontWeight = FontWeight.Bold)
        }
        Txt(title, 83, y - 1, 290, weight = FontWeight.Bold)
        Txt(detail, 83, y + 20, 290, 12, Muted)
    }
    Txt("A damaged box doesn't prove a student is responsible: it may have been damaged before " +
        "pick-up. Serious cases are shared with the dorm office.", 29, 573, 354, 12, Muted,
        align = TextAlign.Center)
    Outline("Back to Help Center", 718, x = 46) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.TellSide(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Tell Your Side", "Opened from a notification, or from Help Center.")

    Box(card(26, 244, 360, 94, shadow = true))
    Txt("Reported by Msjus", 43, 262, 220, weight = FontWeight.Bold)
    Pill("Damaged", 289, 258, 80, RedSoft, Red)
    Txt("“The box was crushed on one corner when I received it.”", 43, 287, 326, 13, Muted)

    Fill(26, 349, 360, 44, Panel)
    Txt("Time left to reply", 42, 362, 200)
    Txt("47h 12m", 220, 359, 150, 18, Red, FontWeight.Black, TextAlign.End)

    Section("Your explanation", 405)
    TextArea(436, 106, text, "It was already dented when the courier gave it to me…") { text = it }
    Txt("✓", 26, 551, 24, 18, Color(0xFF2E8B3E), FontWeight.Bold)
    Txt("Your pick-up photo is attached automatically", 56, 555, 320, 13)
    Txt("Nothing happens to your account during the review.\nIf you don't reply in time, we decide with what we have.",
        16, 584, 380, 12, Muted, align = TextAlign.Center)

    Solid("Send My Reply", 718, x = 46) {
        if (text.isBlank()) notice("Write your explanation first.") else notice(NotSent)
    }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.CreditException(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var reason by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var document by remember { mutableStateOf<Bitmap?>(null) }
    val addDocument = rememberCamera(notice) { document = it }

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Credit Exception", "For when you can't collect packages for a while.")

    Section("Why can't you collect right now?", 146)
    Chip("Illness or injury", 26, 180, 122, reason == 0) { reason = 0 }
    Chip("Accessibility needs", 156, 180, 151, reason == 1) { reason = 1 }
    Chip("Family emergency", 26, 222, 143, reason == 2) { reason = 2 }
    Chip("Other", 177, 222, 64, reason == 3) { reason = 3 }

    Section("Tell us more", 275)
    TextArea(309, 96, text, "I broke my ankle and can't walk to the courier for\n3 weeks…") { text = it }

    DashedBox(26, 420, 360, 58, addDocument)
    Icon(R.drawable.icon_document, 114, 439, 20)
    Txt(if (document == null) "Add a document (optional)" else "Document added ✓",
        142, 441, 220, 13, Blue)

    Fill(26, 493, 360, 81, Panel)
    Icon(R.drawable.icon_plus, 40, 505, 20)
    Txt(buildAnnotatedString {
        append("If approved, you get ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("2 extra credits for 30 days") }
        append(". Student Affairs reviews requests within 2 working days.")
    }, 70, 505, 300, 13)

    Solid("Send Request", 698, x = 46) {
        if (text.isBlank()) notice("Tell us more first.") else notice(NotSent)
    }
    TextAction("Cancel", 767, Red) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.Appeal(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf<Bitmap?>(null) }
    val addEvidence = rememberCamera(notice) { evidence = it }

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Appeal a Decision", "Help Center › Credits and decisions")

    Section("Decision", 132)
    Box(card(26, 166, 360, 122, shadow = true))
    ValueRow("Decision", "3-day suspension", 180)
    ValueRow("Reason", "3rd missed meeting in 90 days", 219)
    ValueRow("Appeal by", "21 Dec 2026", 258, divider = false)

    Section("Why should we look again?", 307)
    TextArea(341, 96, text, "I was in the hospital that evening…") { text = it }

    DashedBox(26, 452, 360, 54, addEvidence)
    Icon(R.drawable.icon_camera_small, 124, 469, 20)
    Txt(if (evidence == null) "Add evidence (optional)" else "Evidence added ✓", 152, 470, 220, 13, Blue)

    Fill(26, 521, 360, 81, Panel)
    Icon(R.drawable.icon_scale, 40, 533, 20)
    Txt("A Student Affairs staff member answers within 5 working days. The decision stays in place until then.",
        70, 532, 290, 13)

    Solid("Send Appeal", 701, x = 46) {
        if (text.isBlank()) notice("Explain why we should look again.") else notice(NotSent)
    }
    TextAction("Cancel", 766, Red) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}
