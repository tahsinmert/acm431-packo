package com.packo.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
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
 * Güven puanı ve hesap durumu (Figma: "Your Standing", "Community Rules",
 * "Out of Credits", "You Missed a Meeting", "Collecting Paused",
 * "Account Suspended", "Account Closed").
 *
 * Veriler LocalAccount'tan gelir (önizlemede tasarım örnekleri). Durum iyi değilse
 * maskot kartına dokununca ilgili ekran açılır; debug sürümünde uzun basınca
 * hepsi önizlenebilir.
 */

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Frame.Standing(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var preview by remember { mutableStateOf(false) }
    val account = LocalAccount.current
    val data = account?.standing
    val state = data?.state ?: "GOOD"
    val detail = when (state) {
        "OUT_OF_CREDITS" -> Screen.OutOfCredits
        "COLLECTING_PAUSED" -> Screen.CollectingPaused
        "SUSPENDED" -> Screen.Suspended
        "CLOSED" -> Screen.Closed
        "WARNED" -> if (data?.current?.rule == "NO_SHOW") Screen.MissedMeeting else Screen.CommunityRules
        else -> null
    }
    val credits = if (account == null) 2 else data?.credits ?: 0
    val maxCredits = data?.maxCredits ?: 3

    BackArrow(23) { navigate(Screen.Profile) }
    PageTitle("Your Standing", "Your credits and record on Packo.", y = 97)

    Box(card(24, 237, 364, 94, shadow = true).then(
        if (BuildConfig.DEBUG) Modifier.combinedClickable(onClick = { detail?.let(navigate) }, onLongClick = { preview = true })
        else Modifier.clickable { detail?.let(navigate) })) {
        DropdownMenu(preview, onDismissRequest = { preview = false }, containerColor = Surface) {
            listOf(
                "Out of Credits" to Screen.OutOfCredits,
                "Missed a Meeting" to Screen.MissedMeeting,
                "Collecting Paused" to Screen.CollectingPaused,
                "Account Suspended" to Screen.Suspended,
                "Account Closed" to Screen.Closed,
            ).forEach { (name, screen) ->
                DropdownMenuItem(text = { Text("Preview: $name") }, onClick = {
                    preview = false
                    navigate(screen)
                })
            }
        }
    }
    Art(R.drawable.standing_mascot, 41, 254, 76, 57)
    if (state == "GOOD") Pill("Good standing", 137, 259, 111, Color(0xFFE1F6E4), Color(0xFF2E8B3E))
    else Pill(state.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), 137, 259, 140, RedSoft, Red)
    Txt(if (state == "GOOD") "No warnings in the last 90 days." else "Tap for details.", 137, 290, 240, 13, Muted)

    Box(card(24, 346, 364, 153, radius = 16, shadow = true))
    Txt("Request credits", 43, 366, 200, 16, Blue, FontWeight.SemiBold)
    Txt("$credits / $maxCredits", 249, 361, 120, 22, Blue, FontWeight.Black, TextAlign.End)
    repeat(maxCredits) {
        Box(area(43 + it * 26, 399, 18, 18).background(if (it < credits) Blue else Color(0xFFD6DEFC), CircleShape))
    }
    Txt("Each pick-up request uses 1 credit. Deliver someone else's package to earn 1 back. " +
        "3 credits is the most you can have.", 43, 426, 310, 13, Muted)

    Box(card(24, 513, 364, 126, radius = 16, shadow = true))
    listOf(
        "Packages collected for others" to (if (account == null) "4" else data?.delivered?.toString() ?: "-"),
        "Pick-ups requested" to (if (account == null) "5" else data?.requested?.toString() ?: "-"),
        "Warnings (last 90 days)" to (if (account == null) "0" else data?.warnings?.toString() ?: "-"),
    )
        .forEachIndexed { index, (label, value) ->
            val y = 528 + index * 39
            Txt(label, 43, y, 250, 13, Muted)
            Txt(value, 300, y, 69, 13, weight = FontWeight.Bold, align = TextAlign.End)
            if (index < 2) Box(area(43, y + 27, 326, 1).background(RowLine))
        }

    Outline("Community Rules", 721, x = 46) { navigate(Screen.CommunityRules) }
    TextAction("Report a problem or appeal", 782, size = 14) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 3)
}

private val Amber = Color(0xFFB7791F)

/** Her kuralın adı ve tekrarlandıkça ağırlaşan yaptırımları. */
private val Rules = listOf(
    Triple("No credits left", 215, "Requests paused → until you deliver 1 package"),
    Triple("Missing an agreed meeting", 273, "Warning → Warning → 3-day → 7-day suspension"),
    Triple("Collector cancels a confirmed pick-up (3 in 30 days)", 331, "Warning → 3-day → 7-day collecting pause"),
    Triple("Late delivery (over 3 days)", 407, "Warning → 7-day suspension"),
    Triple("False pick-up or tracking info", 465, "Warning → 14-day → 30-day suspension"),
    Triple("Damaging a package (if responsible)", 523, "14-day → 60-day suspension"),
    Triple("Losing or stealing a package", 581, "Frozen up to 7 days → permanent ban"),
    Triple("Harassment", 639, "Frozen up to 7 days → 30-day ban → permanent"),
)

private fun penalties(line: String) = buildAnnotatedString {
    val steps = line.split(" → ")
    steps.forEachIndexed { index, step ->
        val color = when {
            step == "Requests paused" -> Blue
            step.startsWith("until") -> Ink
            step == "Warning" || step.startsWith("Frozen") -> Amber
            else -> Red
        }
        withStyle(SpanStyle(color = color)) { append(step) }
        if (index < steps.lastIndex) append(" → ")
    }
}

@Composable
internal fun Frame.CommunityRules(back: () -> Unit, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    BackArrow(23, back)
    PageTitle("Community Rules", "What happens each time a rule is broken.", y = 92)

    Box(card(19, 206, 372, 483, radius = 16, shadow = true))
    Rules.forEachIndexed { index, (title, y, line) ->
        val second = if (index == 2) y + 40 else y + 22
        Txt(title, 36, y, 340, weight = FontWeight.Bold)
        Txt(penalties(line), 36, second, 340, 13)
        if (index < Rules.lastIndex) Box(area(20, second + 24, 370, 1).background(RowLine))
    }

    Fill(19, 704, 372, 81, Panel)
    Icon(R.drawable.nav_help, 33, 716, 20, Blue)
    Txt("Owners can always cancel their own requests. Warnings expire after 90 days. " +
        "You can appeal any decision within 7 days.", 63, 715, 300, 13)
    Navigation(navigate, notice, active = 2)
}

/** Ana ekranın üstünde açılan alt panel. */
@Composable
private fun Frame.Sheet(top: Int, navigate: (Screen) -> Unit, notice: (String) -> Unit, content: @Composable () -> Unit) {
    Menu(navigate, notice)
    Box(area(0, 0, 412, 917).background(Color(0x73000000)).clickable { navigate(Screen.Menu) })
    val shape = RoundedCornerShape(topStart = (32 * scale).dp, topEnd = (32 * scale).dp)
    // Panel parmakla birlikte iner; yeterince sürüklenirse kapanır.
    var drag by remember { mutableStateOf(0f) }
    val limit = with(LocalDensity.current) { (100 * scale).dp.toPx() }
    Box(Modifier.fillMaxSize().offset { IntOffset(0, drag.roundToInt()) }) {
        Box(area(0, top, 412, 917 - top).background(Page, shape)
            .draggable(rememberDraggableState { drag = (drag + it).coerceAtLeast(0f) }, Orientation.Vertical,
                onDragStopped = { if (drag > limit) navigate(Screen.Menu) else drag = 0f })
            .clickable(interactionSource = remember {
                androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {})
        Fill(184, top + 12, 44, 5, Color(0xFFD6DEFC), radius = 3)
        content()
    }
}

@Composable
internal fun Frame.OutOfCredits(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Sheet(397, navigate, notice) {
        Art(R.drawable.credits_mascot, 147, 426, 96, 111)
        Label("Out of Credits", 16, 548, 380, 28, center = true)
        repeat(3) { Box(area(164 + it * 24, 595, 16, 16).background(Color(0xFFD6DEFC), CircleShape)) }
        Txt("You need 1 credit to request a pick-up. Collect and deliver a package for another student to earn one.",
            51, 622, 311, color = OnPageSoft, align = TextAlign.Center)
        Solid("Collect a Package", 759, x = 46) { navigate(Screen.Offer) }
        TextAction("Can't collect right now? Ask for an exception", 820) { navigate(Screen.CreditException) }
        TextAction("Not now", 848, OnPageSoft) { navigate(Screen.Menu) }
    }
}

@Composable
internal fun Frame.MissedMeeting(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    val account = LocalAccount.current
    val missed = account?.standing?.sanctions?.filter { it.rule == "NO_SHOW" }.orEmpty()
    val number = if (account == null) 1 else missed.size.coerceAtLeast(1)
    Sheet(377, navigate, notice) {
        Box(area(161, 412, 68, 68).background(Color(0xFFF6C9C6), CircleShape))
        Icon(R.drawable.icon_alert, 177, 428, 36)
        Label("You Missed a Meeting", 6, 491, 400, 28, center = true)
        Txt(if (account == null) "Duru waited at Kuzey 1 Kız Yurdu Banko on 13 Dec at 21:00."
            else "Recorded on ${formatTime(missed.firstOrNull()?.createdAt)}.", 42, 534, 329,
            color = OnPageSoft, align = TextAlign.Center)
        Pill("Warning ${number.coerceAtMost(2)} of 2", 155, 587, 103, Color(0xFFF6C9C6), Red)
        Fill(37, 624, 338, 81, Panel)
        Icon(R.drawable.icon_clock_outline, 51, 636, 20)
        Txt(buildAnnotatedString {
            append("This is missed meeting number $number. If you miss ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${(3 - number).coerceAtLeast(1)} more") }
            append(" within 90 days, your account is suspended for 3 days.")
        }, 81, 635, 290, 13)
        Solid("I Understand", 759, x = 46) { navigate(Screen.Menu) }
        TextAction("This wasn't my fault? Appeal", 835, Red) { navigate(Screen.Appeal) }
    }
}

@Composable
internal fun Frame.CollectingPaused(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    val account = LocalAccount.current
    val pause = account?.standing?.sanctions?.firstOrNull { it.action == "PAUSE" }
    val hours = millisUntil(pause?.endsAt) / 3_600_000
    Sheet(357, navigate, notice) {
        Label("Collecting Paused", 6, 394, 400, 28, center = true)
        Txt("You cancelled 3 pick-ups you agreed to collect in the last 30 days.", 44, 441, 325,
            color = OnPageSoft, align = TextAlign.Center)
        Box(card(25, 495, 362, 112, shadow = true))
        Txt("You can collect again in", 25, 509, 362, 13, Muted, align = TextAlign.Center)
        Label(if (account == null) "2d 14h" else "${hours / 24}d ${hours % 24}h", 25, 528, 362, 36, center = true)
        Txt(if (account == null) "17 Dec 2026, 09:00 · Next time: 7 days" else formatTime(pause?.endsAt), 25, 575, 362, 12, Muted, align = TextAlign.Center)
        listOf("You can still request pick-ups for yourself", "Cancelling your own requests never counts")
            .forEachIndexed { index, text ->
                Txt("✓", 26, 619 + index * 24, 20, 15, Color(0xFF2E8B3E), FontWeight.Bold)
                Txt(text, 46, 620 + index * 24, 340, 13, OnPage)
            }
        Solid("OK", 759, x = 46) { navigate(Screen.Menu) }
        TextAction("Appeal this decision", 835, Red) { navigate(Screen.Appeal) }
    }
}

@Composable
internal fun Frame.Suspended(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    val account = LocalAccount.current
    val ban = account?.standing?.sanctions?.firstOrNull { it.action == "SUSPEND" || it.action == "FREEZE" }
    PageTitle("Account Suspended", "You can't request or collect packages until " +
        "${if (account == null) "17 Dec" else formatTime(ban?.endsAt, "d MMM")}.")
    Art(R.drawable.sad_mascot, 147, 146, 129, 123)
    Pill(if (account == null) "Suspended for 3 days" else ban?.let(::actionName) ?: "Suspension", 136, 291, 141, RedSoft, Red)
    Box(card(23, 330, 366, 161, radius = 16, shadow = true))
    ValueRow("Reason", if (account == null) "3rd missed meeting in 90 days" else ban?.let { ruleName(it.rule) } ?: "-", 344)
    ValueRow("Started", if (account == null) "14 Dec 2026, 10:30" else formatTime(ban?.createdAt), 383)
    ValueRow("Ends", if (account == null) "17 Dec 2026, 10:30" else formatTime(ban?.endsAt), 422)
    ValueRow("Next time", if (account == null) "7-day suspension" else "See Community Rules", 461, divider = false)
    Txt("Shown instead of Home when you open Packo. You can still use Help Center and Profile.",
        37, 508, 338, 12, OnPageSoft, align = TextAlign.Center)
    Solid("Appeal Decision", 685, x = 46) { navigate(Screen.Appeal) }
    Outline("Community Rules", 754, x = 46) { navigate(Screen.CommunityRules) }
    Navigation(navigate, notice, active = 2)
}

@Composable
internal fun Frame.Closed(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    val account = LocalAccount.current
    val ban = account?.standing?.sanctions?.firstOrNull { it.action == "BAN" }
    PageTitle("Account Closed", "Your account has been permanently closed.")
    Image(painterResource(R.drawable.sad_mascot), null, area(147, 138, 129, 123).alpha(0.7f))
    Pill("Permanent ban", 149, 284, 114, RedSoft, Red)
    Box(card(23, 323, 366, 177, radius = 16, shadow = true))
    Txt("Reason", 42, 337, 90, color = Muted)
    Txt(if (account == null) "Package confirmed lost while in your care" else ban?.let { ruleName(it.rule) } ?: "-", 130, 337, 239, weight = FontWeight.SemiBold,
        align = TextAlign.End)
    Box(area(42, 378, 328, 1).background(RowLine))
    ValueRow("Decided on", if (account == null) "14 Dec 2026" else formatTime(ban?.createdAt, "d MMM yyyy"), 392)
    ValueRow("Shared with", "Yeditepe Student Affairs", 431)
    ValueRow("Appeal by", if (account == null) "21 Dec 2026" else "7 days after decision", 470, divider = false)
    Txt("Shown when you log in. You can't use Packo with this student number any more.",
        56, 518, 300, 12, OnPageSoft, align = TextAlign.Center)
    Solid("Appeal Decision", 702, x = 46) { navigate(Screen.Appeal) }
    TextAction("Contact Student Affairs", 767) { notice("Contacting Student Affairs is not connected yet.") }
    Navigation(navigate, notice, active = 2)
}
