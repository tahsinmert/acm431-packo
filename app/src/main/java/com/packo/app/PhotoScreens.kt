package com.packo.app

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight

/*
 * ÜYE 3 — Teslim alma fotoğrafı ve onayı (Figma: "Take a Photo",
 * "Confirm Pickup Photo", "Waiting For Pick-up Confirmation").
 *
 * Yalnızca arayüz: fotoğraf telefonda tutulur, sunucuya yüklenmez.
 * Backend bağlanınca yükleme ve onay çağrıları bu ekranlardaki düğmelere eklenecek.
 */

private val Line = Color(0xFFB3C6FF)

@Composable
internal fun Frame.TakePhoto(
    photo: Bitmap?,
    onPhoto: (Bitmap) -> Unit,
    navigate: (Screen) -> Unit,
    notice: (String) -> Unit,
) {
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
        if (it != null) onPhoto(it)
    }
    val open = {
        try {
            camera.launch(null)
        } catch (e: ActivityNotFoundException) {
            notice("No camera app was found on this device.")
        }
    }
    Heading("Take a Photo")
    Body("Take a picture of the package so that Sudhs can\nsee that the package has been picked up.", 168)
    PhotoBox(54, 248, 316, 302, photo, open)
    Solid("Confirm Pick up", 617) {
        if (photo == null) notice("Take a photo of the package first.") else navigate(Screen.RequestMeeting)
    }
    Outline("Retake", 702, action = open)
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.ConfirmPhoto(photo: Bitmap?, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Confirm Pickup Photo")
    Body("Confirm the package so that msjus can see that\nthe package has been confirmed.", 146)
    PhotoBox(65, 261, 281, 298, photo)
    Solid("Confirm Photo", 636) { navigate(Screen.WaitMeeting) }
    Outline("Help", 707) { navigate(Screen.Help) }
    Navigation(navigate, notice, active = 1)
}

@Composable
internal fun Frame.WaitPickup(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    Heading("Waiting For Pick-up\nConfirmation")
    Body("Msjus is on their way to pick up your package.", 182)
    Body("We’ll notify you once they’ve taken a photo!", 205)
    Box(card(47, 261, 319, 180))
    Checklist(listOf(
        "You’ve shared the package details." to true,
        "The package is being collected." to false,
        "View and confirm pick up photo." to false,
    ), top = 301)
    WaitingHeart()
    TapAnywhere { navigate(Screen.ConfirmPhoto) }
    Navigation(navigate, notice, active = 1)
}

/** İşaret kutuları ve aralarındaki çizgiden oluşan ilerleme listesi. */
@Composable
internal fun Frame.Checklist(steps: List<Pair<String, Boolean>>, top: Int, left: Int = 64) {
    steps.forEachIndexed { index, (text, done) ->
        val y = top + index * 41
        if (index < steps.lastIndex) Box(area(left + 8, y + 20, 1, 20).background(Line))
        CheckBoxIcon(left, y, done)
        Label(text, left + 25, y - 1, 300, 17, Color.Black, FontWeight.Light)
    }
}

/** Sağ altta kutu taşıyan maskot ve kalp. */
@Composable
internal fun Frame.WaitingHeart() {
    Image(painterResource(R.drawable.waiting_mascot), null,
        area(178, 649, 284, 240).scale(scaleX = -1f, scaleY = 1f),
        contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
}
