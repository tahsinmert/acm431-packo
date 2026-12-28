package com.packo.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Güven puanı, hesap durumu ve şikâyet ekranlarının ortak parçaları. */

internal val Muted = Color(0xFF6E6E73)
internal val Ink = Color(0xFF1E1E1E)
internal val Panel = Color(0xFFEDF1FE)
internal val Red = Color(0xFFD9453C)
internal val RedSoft = Color(0xFFFDE3E3)
internal val RowLine = Color(0xFFEEF1FD)

/** Figma koordinatında serbest metin; [rich] ile renkli ve kalın parçalar verilebilir. */
@Composable
internal fun Frame.Txt(
    text: String, x: Int, y: Int, width: Int, size: Int = 14, color: Color = Ink,
    weight: FontWeight = FontWeight.Normal, align: TextAlign = TextAlign.Start,
) = Txt(AnnotatedString(text), x, y, width, size, color, weight, align)

@Composable
internal fun Frame.Txt(
    text: AnnotatedString, x: Int, y: Int, width: Int, size: Int = 14, color: Color = Ink,
    weight: FontWeight = FontWeight.Normal, align: TextAlign = TextAlign.Start,
) {
    Text(
        text, Modifier.offset((x * scale).dp, (y * verticalScale).dp).width((width * scale).dp),
        color = color, fontSize = (size * scale).sp, fontWeight = weight, letterSpacing = 0.sp,
        lineHeight = (size * 1.3f * scale).sp, textAlign = align,
        fontFamily = if (weight >= FontWeight.Bold) Inter else null,
    )
}

/** Büyük başlık ve altındaki gri açıklama. */
@Composable
internal fun Frame.PageTitle(title: String, subtitle: String, y: Int = 48) {
    Label(title, 6, y, 400, 30, center = true)
    Txt(subtitle, 16, y + 45, 380, color = OnPageSoft, align = TextAlign.Center)
}

@Composable
internal fun Frame.Section(text: String, y: Int) {
    Txt(text, 26, y, 360, 16, Blue, FontWeight.SemiBold)
}

/** Düz renkli yuvarlatılmış zemin. */
@Composable
internal fun Frame.Fill(x: Int, y: Int, width: Int, height: Int, color: Color, radius: Int = 13) {
    Box(area(x, y, width, height).background(color, RoundedCornerShape((radius * scale).dp)))
}

/** Hap biçimli etiket. */
@Composable
internal fun Frame.Pill(text: String, x: Int, y: Int, width: Int, fill: Color, color: Color) {
    Box(area(x, y, width, 25).background(fill, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
        Text(text, color = color, fontSize = (13 * scale).sp, fontWeight = FontWeight.Bold,
            lineHeight = (15 * scale).sp, letterSpacing = 0.sp)
    }
}

/** Seçilebilir seçenek. */
@Composable
internal fun Frame.Chip(text: String, x: Int, y: Int, width: Int, selected: Boolean, pick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val box = if (selected) area(x, y, width, 34).background(Blue, shape)
        else area(x, y, width, 34).background(Surface, shape)
    Box(box.drawBehind {
        if (!selected) drawRoundRect(Color(0xFFB3C6FF), style = Stroke(1.dp.toPx()),
            cornerRadius = CornerRadius(size.height / 2))
    }.clickable(role = Role.RadioButton, onClick = pick), contentAlignment = Alignment.Center) {
        Text(text, color = if (selected) Color.White else Blue, fontSize = (13 * scale).sp,
            fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    }
}

/** Çok satırlı yazı alanı. */
@Composable
internal fun Frame.TextArea(y: Int, height: Int, value: String, hint: String, update: (String) -> Unit) {
    BasicTextField(
        value, { update(it.take(500)) }, modifier = card(26, y, 360, height),
        textStyle = TextStyle(color = Ink, fontSize = (14 * scale).sp),
        decorationBox = { input ->
            Box(Modifier.fillMaxSize().padding((14 * scale).dp)) {
                if (value.isEmpty()) Text(hint, color = Muted, fontSize = (14 * scale).sp,
                    lineHeight = (17 * scale).sp, letterSpacing = 0.sp)
                input()
            }
        },
    )
}

/** Kesik çizgili "ekle" kutusu. */
@Composable
internal fun Frame.DashedBox(x: Int, y: Int, width: Int, height: Int, action: () -> Unit) {
    Box(area(x, y, width, height).drawBehind {
        drawRoundRect(Blue, cornerRadius = CornerRadius((13 * scale).dp.toPx()),
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
    }.clickable(role = Role.Button, onClick = action))
}

/** Solda etiket, sağda değer yazan tablo satırı. */
@Composable
internal fun Frame.ValueRow(label: String, value: String, y: Int, divider: Boolean = true) {
    Txt(label, 42, y, 120, color = Muted)
    Txt(value, 140, y, 229, weight = FontWeight.SemiBold, align = TextAlign.End)
    if (divider) Box(area(42, y + 26, 328, 1).background(RowLine))
}
