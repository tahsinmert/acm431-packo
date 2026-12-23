package com.packo.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Akış ekranlarının (eşleşme sonrası, buluşma, şikâyet) ortak parçaları. */

internal val Coral = Color(0xFFFF6868)

/** Figma'daki dolu düğme; [Frame.Action]'dan farkı rengin seçilebilmesi. */
@Composable
internal fun Frame.Solid(text: String, y: Int, fill: Color = Blue, x: Int = 47, width: Int = 319,
                         height: Int = 57, shadow: Boolean = false, action: () -> Unit) {
    val shape = RoundedCornerShape((13 * scale).dp)
    Box(area(x, y, width, height).then(if (shadow) Modifier.shadow(3.dp, shape) else Modifier)
        .clip(shape).background(fill).clickable(role = Role.Button, onClick = action),
        contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = (18 * scale).sp, fontWeight = FontWeight.Bold,
            fontFamily = Inter, letterSpacing = 0.sp)
    }
}

/** Beyaz zemin, mavi çerçeveli ikincil düğme. */
@Composable
internal fun Frame.Outline(text: String, y: Int, x: Int = 47, width: Int = 319, height: Int = 57,
                           action: () -> Unit) {
    val shape = RoundedCornerShape((13 * scale).dp)
    Box(area(x, y, width, height).clip(shape).background(Color.White).border(0.5.dp, Blue, shape)
        .clickable(role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
        Text(text, color = Blue, fontSize = (18 * scale).sp, fontWeight = FontWeight.Bold,
            fontFamily = Inter, letterSpacing = 0.sp)
    }
}

/** Ortalanmış ekran başlığı. */
@Composable
internal fun Frame.Heading(text: String, y: Int = 96, size: Int = 26) {
    Label(text, 16, y, 380, size, center = true)
}

/** Ortalanmış açıklama metni. */
@Composable
internal fun Frame.Body(text: String, y: Int, color: Color = Color.Black, size: Int = 15) {
    Label(text, 6, y, 400, size, color, FontWeight.Normal, center = true)
}

/** Metin bağlantısı: verilen merkezde, dokunma alanı metinden geniş. */
@Composable
internal fun Frame.TextAction(text: String, y: Int, color: Color = Blue, size: Int = 14, action: () -> Unit) {
    Box(area(56, y, 300, 26).clickable(role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
        Text(text, color = color, fontSize = (size * scale).sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
    }
}

/** Sol üstteki geri oku. */
@Composable
internal fun Frame.BackArrow(y: Int, action: () -> Unit) {
    Box(area(10, y - 9, 44, 44).clickable(role = Role.Button, onClickLabel = "Back", onClick = action))
    Icon(R.drawable.help_back, 19, y, 26)
}

/** Bekleme ekranlarında prototipteki gibi ekrana dokunmak sonraki adımı gösterir. */
@Composable
internal fun Frame.TapAnywhere(action: () -> Unit) {
    Box(area(0, 0, 412, 830).clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = action))
}

/** Beyaz kutu içinde kamera simgesi; çekilen fotoğraf varsa onu gösterir. */
@Composable
internal fun Frame.PhotoBox(x: Int, y: Int, width: Int, height: Int, photo: android.graphics.Bitmap?,
                            action: (() -> Unit)? = null) {
    val shape = RoundedCornerShape((13 * scale).dp)
    Box(card(x, y, width, height).then(
        if (action != null) Modifier.clickable(role = Role.Button, onClickLabel = "Take photo", onClick = action)
        else Modifier), contentAlignment = Alignment.Center) {
        if (photo == null) {
            Image(painterResource(R.drawable.icon_camera_large), "Camera", Modifier.size((109 * scale).dp))
        } else {
            Image(photo.asImageBitmap(), "Package photo",
                Modifier.fillMaxSize().clip(shape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
    }
}
