package com.packo.app

import org.json.JSONObject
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
 * Metinler sunucuya gönderilir. Fotoğraf ve belge ekleri henüz yüklenmez (depolama yok).
 * Oturum yoksa (önizleme) tasarımdaki örnek içerik gösterilir.
 */

private const val NotSent = "Nothing was sent: you are not logged in."

private val CategoryCodes = listOf("DAMAGED", "WRONG_PACKAGE", "MISSING_ITEMS", "NO_SHOW", "BEHAVIOUR", "OTHER")
private val ReasonCodes = listOf("ILLNESS_OR_INJURY", "ACCESSIBILITY", "FAMILY_EMERGENCY", "OTHER")

private fun sent(account: AccountState, attached: Boolean) =
    account.notice(if (attached) "Sent. Photos are not uploaded yet." else "Sent.")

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
    val account = LocalAccount.current
    val choices: List<Pair<String?, String>> = account?.history?.filter { it.status != "CANCELLED" }?.map {
        it.matchId to "${it.carrier} · with ${it.partner} · ${formatTime(it.updatedAt, "d MMM")}"
    } ?: listOf(null to "Aras Kargo · with Duru · 11 Dec", null to "MNG Kargo · with Clara · 28 Oct")
    var chosen by remember { mutableStateOf<String?>(null) }
    val selected = choices.firstOrNull { it.second == chosen } ?: choices.firstOrNull()
    val pickup = selected?.second ?: "No pick-ups yet"
    var choosing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val addPhoto = rememberCamera(notice) { photo = it }

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Report a Problem", "Help Center › Report something")

    Section("Which pick-up?", 156)
    Box(card(26, 185, 360, 52).clickable(role = Role.DropdownList) { choosing = true }) {
        DropdownMenu(choosing, onDismissRequest = { choosing = false }, containerColor = Surface) {
            choices.forEach { (_, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { chosen = label; choosing = false })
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

    Txt("You can report up to 24 hours after the handover.\nThe other student can reply too.",
        26, 629, 360, 12, OnPageSoft, align = TextAlign.Center)

    Solid("Send Report", 721, x = 46) {
        val match = selected?.first
        when {
            text.isBlank() -> notice("Describe what happened first.")
            account == null -> notice(NotSent)
            match == null -> notice("You have no pick-up to report.")
            else -> account.send("/v1/reports", JSONObject().put("matchId", match)
                .put("category", CategoryCodes[kind]).put("description", text.trim())) {
                sent(account, photo != null)
                navigate(Screen.ReportStatus)
            }
        }
    }
    TextAction("Cancel", 790, Red) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.ReportStatus(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    BackArrow(23) { navigate(Screen.Help) }
    val account = LocalAccount.current
    val report = account?.cases?.firstOrNull { it.type == "REPORT" && it.openedByMe }
    val carrier = account?.history?.firstOrNull { it.matchId == report?.matchId }?.carrier
    if (account != null && report == null) {
        PageTitle("Report Status", "You have not reported anything yet.")
        Outline("Back to Help Center", 718, x = 46) { navigate(Screen.Help) }
        Navigation(navigate, notice, active = 2)
        return
    }
    val decided = report != null && report.status != "UNDER_REVIEW"
    PageTitle("Report Status", if (report == null) "Report #PK-2041 · Aras Kargo"
        else "Report #${report.id.take(6).uppercase()} · ${carrier.orEmpty()}")
    Pill(if (decided) report!!.status.lowercase().replaceFirstChar(Char::uppercase) else "Under review",
        155, 228, 102, Panel, Blue)

    Box(card(24, 285, 364, 266, radius = 16, shadow = true))
    val steps = if (report == null) listOf(
        "Package collected" to "Duru photographed the package · 10 Dec",
        "Package handed over" to "QR scanned at Kuzey 1 · 11 Dec, 21:04",
        "Problem reported" to "Damaged box, 2 photos · 11 Dec, 21:30",
        "Students affair inspection" to "Duru has until 13 Dec, 21:30 to reply",
        "Decision" to "Within 5 working days",
    ) else listOf(
        "Package collected" to "With ${carrier ?: "your partner"}",
        "Package handed over" to "See Parcel History",
        "Problem reported" to "Sent ${formatTime(report.createdAt)}",
        "Students affair inspection" to if (report.reply != null) "The other student replied"
            else "Reply possible until ${formatTime(report.replyDue)}",
        "Decision" to if (decided) report.status.lowercase() else "Within 5 working days",
    )
    val done = if (decided) 5 else 3
    steps.forEachIndexed { index, (title, detail) ->
        val y = 304 + index * 48
        val pending = Color(0xFFD6DEFC)
        if (index < steps.lastIndex) {
            Box(area(55, y + 26, 2, 22).background(if (index < done) Blue else pending))
        }
        Box(area(43, y, 26, 26).then(
            if (index < done) Modifier.background(Blue, CircleShape)
            else Modifier.border(2.dp, if (index == done) Blue else pending, CircleShape)),
            contentAlignment = Alignment.Center) {
            if (index < done) Text("✓", color = Color.White, fontSize = (13 * scale).sp,
                lineHeight = (15 * scale).sp, fontWeight = FontWeight.Bold)
        }
        Txt(title, 83, y - 1, 290, weight = FontWeight.Bold)
        Txt(detail, 83, y + 20, 290, 12, Muted)
    }
    Txt("A damaged box doesn't prove a student is responsible: it may have been damaged before " +
        "pick-up. Serious cases are shared with the dorm office.", 29, 573, 354, 12, OnPageSoft,
        align = TextAlign.Center)
    Outline("Back to Help Center", 718, x = 46) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.TellSide(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val account = LocalAccount.current
    val open = account?.cases?.firstOrNull {
        it.type == "REPORT" && !it.openedByMe && it.reply == null && it.status == "UNDER_REVIEW"
    }

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Tell Your Side", "Opened from a notification, or from Help Center.")

    if (account != null && open == null) {
        Txt("Nobody is waiting for your reply.", 26, 260, 360, color = OnPageSoft, align = TextAlign.Center)
        Navigation(navigate, notice, active = 2)
        return
    }
    val reporter = account?.history?.firstOrNull { it.matchId == open?.matchId }?.partner
    val hours = millisUntil(open?.replyDue) / 60000

    Box(card(26, 244, 360, 94, shadow = true))
    Txt("Reported by ${if (account == null) "Msjus" else reporter.orEmpty()}", 43, 262, 220, weight = FontWeight.Bold)
    Pill(open?.category?.let { ReportKinds.getOrNull(CategoryCodes.indexOf(it)) } ?: "Damaged", 289, 258, 80, RedSoft, Red)
    Txt("“${open?.description ?: "The box was crushed on one corner when I received it."}”", 43, 287, 326, 13, Muted)

    Fill(26, 349, 360, 44, Panel)
    Txt("Time left to reply", 42, 362, 200)
    Txt(if (open == null) "47h 12m" else "${hours / 60}h ${hours % 60}m", 220, 359, 150, 18, Red, FontWeight.Black, TextAlign.End)

    Section("Your explanation", 405)
    TextArea(436, 106, text, "It was already dented when the courier gave it to me…") { text = it }
    Txt("✓", 26, 551, 24, 18, Color(0xFF2E8B3E), FontWeight.Bold)
    Txt("Photos are not attached yet", 56, 555, 320, 13, OnPage)
    Txt("Nothing happens to your account during the review.\nIf you don't reply in time, we decide with what we have.",
        16, 584, 380, 12, OnPageSoft, align = TextAlign.Center)

    Solid("Send My Reply", 718, x = 46) {
        when {
            text.isBlank() -> notice("Write your explanation first.")
            account == null || open == null -> notice(NotSent)
            else -> account.send("/v1/reports/${open.id}/reply", JSONObject().put("reply", text.trim())) {
                sent(account, false)
                navigate(Screen.Help)
            }
        }
    }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.CreditException(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var reason by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    var document by remember { mutableStateOf<Bitmap?>(null) }
    val addDocument = rememberCamera(notice) { document = it }
    val account = LocalAccount.current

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
        when {
            text.isBlank() -> notice("Tell us more first.")
            account == null -> notice(NotSent)
            else -> account.send("/v1/credit-exceptions",
                JSONObject().put("reason", ReasonCodes[reason]).put("explanation", text.trim())) {
                sent(account, document != null)
                navigate(Screen.Help)
            }
        }
    }
    TextAction("Cancel", 767, Red) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.Appeal(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf<Bitmap?>(null) }
    val addEvidence = rememberCamera(notice) { evidence = it }
    val account = LocalAccount.current
    val sanction = account?.standing?.current

    BackArrow(23) { navigate(Screen.Help) }
    PageTitle("Appeal a Decision", "Help Center › Credits and decisions")

    Section("Decision", 132)
    Box(card(26, 166, 360, 122, shadow = true))
    ValueRow("Decision", if (account == null) "3-day suspension" else sanction?.let(::actionName) ?: "None", 180)
    ValueRow("Reason", if (account == null) "3rd missed meeting in 90 days" else sanction?.let { ruleName(it.rule) } ?: "-", 219)
    ValueRow("Appeal by", if (account == null) "21 Dec 2026" else sanction?.let {
        // Karardan sonraki 7 gün.
        formatTime(it.createdAt, "d MMM") + " + 7 days"
    } ?: "-", 258, divider = false)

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
        when {
            text.isBlank() -> notice("Explain why we should look again.")
            account == null -> notice(NotSent)
            sanction == null -> notice("There is no decision to appeal.")
            else -> account.send("/v1/appeals", JSONObject().put("sanctionId", sanction.id).put("explanation", text.trim())) {
                sent(account, evidence != null)
                navigate(Screen.Standing)
            }
        }
    }
    TextAction("Cancel", 766, Red) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 2)
}
