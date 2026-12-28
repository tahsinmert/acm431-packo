package com.packo.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * ÜYE 1 — Yardım Merkezi ve sık sorulan sorular (Figma: "Help Center" ve "FAQ").
 *
 * Şikâyet, itiraz ve kredi işlemlerinin backend'i yok. Şikâyet uyarısı ve
 * "Your reports" kartı tasarımdaki örnek içeriktir.
 */

private val Alert: Color get() = if (darkMode) Color(0xFFFBE3E1) else Color(0x4DFF6868)

@Composable
internal fun Frame.HelpCenter(navigate: (Screen) -> Unit, report: (Int) -> Unit, notice: (String) -> Unit) {
    Box(area(8, 4, 44, 44).clickable(role = Role.Button) { navigate(Screen.Menu) })
    Icon(R.drawable.help_back, 17, 13, 26)
    Label("Help Center", 20, 96, 372, 32, center = true)

    val account = LocalAccount.current
    val toReply = account?.cases?.firstOrNull {
        it.type == "REPORT" && !it.openedByMe && it.reply == null && it.status == "UNDER_REVIEW"
    }
    val mine = account?.cases?.firstOrNull { it.type == "REPORT" && it.openedByMe }

    if (account == null || toReply != null) {
        Box(area(24, 177, 364, 58).clip(RoundedCornerShape((16 * scale).dp)).background(Alert)
            .clickable(role = Role.Button) { navigate(Screen.TellSide) })
        Icon(R.drawable.help_warning, 38, 195, 22)
        Label("A report about you needs a reply", 72, 189, 275, 14, Ink)
        Label(if (account == null) "Msjus · damaged box · 47h left"
            else "${millisUntil(toReply?.replyDue) / 3_600_000}h left to reply", 72, 207, 275, 13, Muted, FontWeight.Normal)
        Icon(R.drawable.help_warning_chevron, 356, 197, 18)
    }

    Label("Report something & FAQ", 24, 255, 364, 16, Blue, FontWeight.SemiBold)
    Box(card(24, 290, 364, 207, radius = 16))
    ListRow(R.drawable.help_box, "A package was damaged, wrong or missing", 24, 291, 364, 60) { report(0) }
    ListRow(R.drawable.help_clock, "Someone didn't show up", 24, 351, 364, 49) { report(3) }
    ListRow(R.drawable.help_frown, "Someone behaved inappropriately", 24, 400, 364, 50,
        divider = false, iconTint = Blue) { report(4) }
    ListRow(R.drawable.help_chat, "FAQ", 24, 450, 364, 46, divider = false) { navigate(Screen.Faq) }

    Label("Credits and decisions", 24, 516, 364, 16, Blue, FontWeight.SemiBold)
    Box(card(24, 551, 376, 149, radius = 16))
    ListRow(R.drawable.help_plus, "Ask for a credit exception", 24, 552, 376, 49) { navigate(Screen.CreditException) }
    ListRow(R.drawable.help_scale, "Appeal a decision", 24, 601, 376, 49) { navigate(Screen.Appeal) }
    ListRow(R.drawable.help_book, "Community Rules", 24, 650, 376, 49, divider = false) { navigate(Screen.CommunityRules) }

    if (account == null || mine != null) {
        Label("Your reports", 24, 715, 364, 16, Blue, FontWeight.SemiBold)
        Box(card(24, 750, 364, 60, radius = 16))
        ListRow(R.drawable.help_report, if (mine == null) "#PK-2041 ·\nDamaged box" else "#${mine.id.take(6).uppercase()}", 24, 751, 364, 58,
            badge = if (mine == null || mine.status == "UNDER_REVIEW") "Under review"
                else mine.status.lowercase().replaceFirstChar(Char::uppercase), divider = false, action = { navigate(Screen.ReportStatus) })
    }

    Navigation(navigate, notice, active = 2)
}

private val Questions = listOf(
    "What is Packo and how does it work?" to
        "Packo is a package collection app designed for Yeditepe University students. It allows students to either request help collecting their package or help others by picking up and delivering package. Through automatic matching, guided delivery steps, and QR code verification, Packo makes package collection easier, safer, and more convenient on campus.",
    "Who can use Packo?" to
        "Packo is designed for Yeditepe University students who need help collecting a package or want to help others by collecting and delivering packages.",
    "Can I both receive and deliver packages?" to
        "Yes! You can request help collecting your own package or help another student by collecting and delivering theirs.",
    "How does automatic matching work?" to
        "Packo matches students who need help collecting packages with students who are available to pick them up from the same delivery company.",
    "How do I request help collecting my package?" to
        "Select the option to receive a package, enter your delivery company and package details, and follow the steps provided by the app.",
    "How can I deliver a package for another student?" to
        "Select the option to help collect a package, enter your delivery details, and follow the app's instructions to complete the process.",
    "How do I communicate with the other student?" to
        "Packo guides both students through the collection and delivery process using predefined steps, without the need for private messaging.",
    "How will I know if my package has been collected?" to
        "The student collecting your package uploads a photo showing its barcode and tracking number. You can view the confirmation in the app.",
    "How do I know where to hand over or receive my package?" to
        "Packo guides both students through the delivery process and helps them coordinate the handover using the app's delivery steps.",
    "How is the package handover confirmed?" to
        "The student delivering the parcel taps the \"Hand Over Package\" button to generate a QR code. The package owner scans the code to confirm the handover.",
    "Why is QR code verification required?" to
        "QR code verification confirms that the package has been handed over in person and helps make the delivery process more secure.",
)

@Composable
internal fun Frame.Faq(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(-1) }

    Label("FAQ", 34, 98, 300, 36)
    Label("Find answers to frequently asked questions.", 34, 140, 360, 15, OnPageSoft, FontWeight.Medium)
    Art(R.drawable.faq_mascot, 264, 189, 105, 61)

    Column(area(20, 244, 372, 660).verticalScroll(rememberScrollState())) {
        Questions.forEachIndexed { index, (question, answer) ->
            val shape = RoundedCornerShape((13 * scale).dp)
            Column(Modifier.fillMaxWidth().clip(shape).background(Surface).border(0.5.dp, Blue, shape)
                .clickable(role = Role.Button) { open = if (open == index) -1 else index }) {
                Row(Modifier.fillMaxWidth().heightIn(min = (68 * scale).dp).padding(horizontal = (15 * scale).dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(question, Modifier.weight(1f), color = Blue, fontSize = (15 * scale).sp, letterSpacing = 0.sp,
                        fontWeight = FontWeight.Bold)
                    Image(painterResource(R.drawable.faq_chevron), null,
                        Modifier.size((14.5f * scale).dp, (9.25f * scale).dp)
                            .rotate(if (open == index) 180f else 0f))
                }
                if (open == index) {
                    Text(answer, Modifier.padding(
                        start = (15 * scale).dp, end = (15 * scale).dp, bottom = (15 * scale).dp),
                        color = Color.Black, fontSize = (14 * scale).sp)
                }
            }
            Spacer(Modifier.height((29 * scale).dp))
        }
        // Son soru alt menünün arkasında kalmasın.
        Spacer(Modifier.height((90 * scale).dp))
    }

    Navigation(navigate, notice, active = 2)
}
