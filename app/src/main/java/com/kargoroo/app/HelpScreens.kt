package com.kargoroo.app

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * ÜYE 1 — Yardım Merkezi ve sık sorulan sorular (Figma: "Help Center" ve "FQA").
 *
 * Şikâyet, itiraz ve kredi işlemlerinin backend'i yok. Tasarımdaki örnek şikâyet
 * uyarısı ("A report about you needs a reply") gerçek sanılmasın diye gösterilmiyor.
 */

private val Line = Color(0xFFE6E8F5)

@Composable
internal fun Frame.HelpCenter(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    val soon: (String) -> Unit = { notice("$it is not available yet.") }

    Box(area(8, 10, 40, 36).clickable(role = Role.Button) { navigate(Screen.Menu) },
        contentAlignment = Alignment.Center) {
        Text("‹", color = Blue, fontSize = (30 * scale).sp)
    }
    Label("Help Center", 20, 96, 372, 30, center = true)

    Label("Report something & FQA", 24, 195, 364, 15)
    Box(card(24, 220, 364, 206))
    HelpRow(221, 58, "A package was damaged, wrong or missing") { soon("Reporting") }
    HelpRow(281, 46, "Someone didn't show up") { soon("Reporting") }
    HelpRow(330, 50, "Someone behaved inappropriately") { soon("Reporting") }
    HelpRow(382, 43, "FQA", last = true) { navigate(Screen.Faq) }

    Label("Credits and decisions", 24, 456, 364, 15)
    Box(card(24, 481, 364, 149))
    HelpRow(482, 48, "Ask for a credit exception") { soon("Credit exceptions") }
    HelpRow(532, 48, "Appeal a decision") { soon("Appeals") }
    HelpRow(582, 47, "Community Rules", last = true) { soon("Community Rules") }

    Navigation(navigate, notice, active = 2)
}

@Composable
private fun Frame.HelpRow(y: Int, height: Int, title: String, last: Boolean = false, action: () -> Unit) {
    Row(area(40, y, 332, height).clickable(role = Role.Button, onClick = action),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = Color.Black, fontSize = (15 * scale).sp,
            lineHeight = (19 * scale).sp)
        Text("›", color = Blue, fontSize = (20 * scale).sp)
    }
    if (!last) Box(area(25, y + height, 362, 1).background(Line))
}

// Soru ve cevaplar Figma'daki "FQA" bileşeninden.
private val Questions = listOf(
    "What is Pako and how does it work?" to
        "Pako is a package collection app designed for Yeditepe University students. It allows students to either request help collecting their package or help others by picking up and delivering package. Through automatic matching, guided delivery steps, and QR code verification, Pako makes package collection easier, safer, and more convenient on campus.",
    "Who can use Pako?" to
        "Pako is designed for Yeditepe University students who need help collecting a package or want to help others by collecting and delivering packages.",
    "Can I both receive and deliver packages?" to
        "Yes! You can request help collecting your own package or help another student by collecting and delivering theirs.",
    "How does automatic matching work?" to
        "Pako matches students who need help collecting packages with students who are available to pick them up from the same delivery company.",
    "How do I request help collecting my package?" to
        "Select the option to receive a package, enter your delivery company and package details, and follow the steps provided by the app.",
    "How can I deliver a package for another student?" to
        "Select the option to help collect a package, enter your delivery details, and follow the app's instructions to complete the process.",
    "How do I communicate with the other student?" to
        "Pako guides both students through the collection and delivery process using predefined steps, without the need for private messaging.",
    "How will I know if my package has been collected?" to
        "The student collecting your package uploads a photo showing its barcode and tracking number. You can view the confirmation in the app.",
    "How do I know where to hand over or receive my package?" to
        "Pako guides both students through the delivery process and helps them coordinate the handover using the app's delivery steps.",
    "How is the package handover confirmed?" to
        "The student delivering the parcel taps the \"Hand Over Package\" button to generate a QR code. The package owner scans the code to confirm the handover.",
    "Why is QR code verification required?" to
        "QR code verification confirms that the package has been handed over in person and helps make the delivery process more secure.",
)

@Composable
internal fun Frame.Faq(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(-1) }

    Label("FQA", 34, 98, 300, 36)
    Label("Find answers to frequently asked questions.", 34, 140, 360, 15, Color(0xFF57585D), FontWeight.Medium)
    Art(R.drawable.faq_mascot, 262, 187, 110, 64)

    Column(area(20, 244, 372, 660).verticalScroll(rememberScrollState())) {
        Questions.forEachIndexed { index, (question, answer) ->
            val shape = RoundedCornerShape((13 * scale).dp)
            Column(Modifier.fillMaxWidth().clip(shape).background(Color.White).border(0.5.dp, Blue, shape)
                .clickable(role = Role.Button) { open = if (open == index) -1 else index }) {
                Row(Modifier.fillMaxWidth().heightIn(min = (68 * scale).dp).padding(horizontal = (15 * scale).dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(question, Modifier.weight(1f), color = Blue, fontSize = (15 * scale).sp,
                        fontWeight = FontWeight.Bold)
                    Text(if (open == index) "⌃" else "⌄", color = Blue, fontSize = (18 * scale).sp,
                        fontWeight = FontWeight.Bold)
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
