package com.packo.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * ÜYE 3 — Eşleşme iptali (Figma: "Cancel This Match", "Why Are You Cancelling",
 * "Match Cancelled").
 *
 * Yalnızca arayüz: sunucudaki eşleşme henüz iptal edilmez. Seçilen neden
 * onReason'a gelir; iptal çağrısı oraya bağlanacak.
 */

@Composable
internal fun Frame.CancelMatch(
    confirm: () -> Unit,
    keep: () -> Unit,
    navigate: (Screen) -> Unit,
    notice: (String) -> Unit,
) {
    Heading("Cancel This Match?", y = 80)
    Body("Once cancelled you won’t be able to continue this match.", 137)
    Body("Your match will be notified.", 162)
    Art(R.drawable.cancel_mascot, 52, 294, 258, 246)
    Solid("Cancel the match", 618, fill = Coral, shadow = true, action = confirm)
    Outline("Keep the match", 689, x = 46, height = 61, action = keep)
    Navigation(navigate, notice, active = 1)
}

private val Reasons = listOf(
    "I no longer need my package",
    "Found another option",
    "Change in plans",
    "I’m not available anymore",
    "Other",
)

@Composable
internal fun Frame.CancelReason(
    onReason: (String) -> Unit,
    back: () -> Unit,
    navigate: (Screen) -> Unit,
    notice: (String) -> Unit,
) {
    Heading("Why Are You Cancelling This\nMatch?", y = 80)
    Body("Your feedback helps us improve Packo.", 180)
    Reasons.forEachIndexed { index, reason ->
        val y = 289 + index * 82
        Box(card(44, y, 319, 57).clickable(role = Role.Button) { onReason(reason) },
            contentAlignment = Alignment.CenterStart) {
            Text(reason, Modifier.padding(horizontal = (13 * scale).dp), color = Blue,
                fontSize = (16 * scale).sp, letterSpacing = 0.sp)
        }
    }
    TextAction("Go Back.", 746, size = 18, action = back)
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.MatchCancelled(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Match Cancelled", y = 83)
    Body("This match has been cancelled.\nYou can look for a new match whenever you are ready.", 144)
    Art(R.drawable.cancelled_mascot, 58, 287, 312, 292)
    Solid("Find a New Match", 618, shadow = true) { navigate(Screen.Menu) }
    Navigation(navigate, notice, active = 1)
}
