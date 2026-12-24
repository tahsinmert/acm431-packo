package com.packo.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/*
 * ÜYE 1 — Şifre yenileme ekranları (Figma: "Forgot Password", "Verification", "New Password").
 *
 * Aynı doğrulama ekranı kayıt onayında da kullanılır. İstekler MainActivity'de yapılır.
 */

private const val CodeLength = 5
private val CodeBoxX = listOf(61, 121, 182, 244, 305)
private val CodeBoxWidth = listOf(47, 48, 49, 48, 47)

@Composable
internal fun Frame.ForgotPassword(send: (String) -> Unit, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var mail by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }

    Label("Forgot Password", 20, 95, 372, 26, center = true)
    Field("Student Mail", 287, mail) { mail = it }
    Field("Student Number", 369, number) { number = it }
    // Maskotun elleri kutunun üstüne geldiği için kutulardan sonra çiziliyor.
    Art(R.drawable.forgot_mascot, 117, 190, 181, 109)
    Action("Continue", 618, x = 47, width = 319, size = 18) {
        if (mail.isBlank() || number.isBlank()) notice("Please complete all fields.")
        else send(mail.trim())
    }
    LogInFooter(navigate)
    LockedNavigation(notice)
}

@Composable
internal fun Frame.Verification(
    resendCode: () -> Unit, verify: (String) -> Unit,
    navigate: (Screen) -> Unit, notice: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }

    Label("Verification", 20, 95, 372, 26, center = true)
    Label("Enter verification code", 20, 152, 372, 24, Color.Black, FontWeight.Normal, center = true)

    BasicTextField(
        value = code,
        onValueChange = { new -> code = new.filter { it.isDigit() }.take(CodeLength) },
        modifier = area(61, 263, 291, 80),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = TextStyle(color = Color.Transparent),
        decorationBox = {
            Box(Modifier.fillMaxSize())
        },
    )
    repeat(CodeLength) { index ->
        val x = CodeBoxX[index]
        val width = CodeBoxWidth[index]
        Box(card(x, 263, width, 80, radius = 8))
        Label(code.getOrNull(index)?.toString().orEmpty(), x, 286, width, 26, center = true)
    }

    val resend = buildAnnotatedString {
        withStyle(SpanStyle(color = Color.Black, fontWeight = FontWeight.ExtraLight)) { append("Didn’t receive a code?  ") }
        withStyle(SpanStyle(color = Blue, fontWeight = FontWeight.Medium)) { append("Resend.") }
    }
    Box(area(56, 388, 300, 28).clickable(onClick = resendCode),
        contentAlignment = Alignment.Center) {
        Text(resend, fontSize = (15 * scale).sp, textAlign = TextAlign.Center)
    }

    Action("Continue", 618, x = 47, width = 319, size = 18) {
        if (code.length < CodeLength) notice("Enter the 5 digit code.")
        else verify(code)
    }
    LogInFooter(navigate)
    LockedNavigation(notice)
}

@Composable
internal fun Frame.NewPassword(save: (String) -> Unit, notice: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    Label("New Password", 20, 95, 372, 26, center = true)
    // Figma: 0,8 sn sonra maskot kutunun arkasından 0,3 sn'de (linear) yükselir.
    val hidden = remember { Animatable(1f) }
    LaunchedEffect(Unit) { hidden.animateTo(0f, tween(300, delayMillis = 800, easing = LinearEasing)) }
    Box(area(127, 207, 146, 80).clipToBounds()) {
        Image(painterResource(R.drawable.newpw_body), null,
            Modifier.fillMaxSize().graphicsLayer { translationY = size.height * hidden.value * (83f / 80f) },
            contentScale = ContentScale.FillBounds)
    }
    Field("Password", 287, password, x = 43, hint = "Enter new password") { password = it }
    Field("Password", 369, confirm, x = 43, hint = "Confirm Password") { confirm = it }
    Art(R.drawable.password_hands, 93, 264, 215, 42)
    Action("Continue", 618, x = 47, width = 319, size = 18) {
        when {
            password.isBlank() || confirm.isBlank() -> notice("Please complete all fields.")
            password != confirm -> notice("The passwords do not match.")
            password.length < 8 -> notice("Use at least 8 characters.")
            else -> save(password)
        }
    }
    LockedNavigation(notice)
}

// Tasarımda bu ekranlarda da alt menü var; giriş yapılmadan menü açılmamalı.
@Composable
private fun Frame.LockedNavigation(notice: (String) -> Unit) {
    Navigation({ notice("Log in first to use the menu.") }, notice)
}

@Composable
private fun Frame.LogInFooter(navigate: (Screen) -> Unit) {
    val footer = buildAnnotatedString {
        withStyle(SpanStyle(color = Color.Black)) { append("Already have an account?  ") }
        withStyle(SpanStyle(color = Blue, fontWeight = FontWeight.SemiBold)) { append("Log In.") }
    }
    Box(area(56, 710, 300, 28).clickable { navigate(Screen.Login) }, contentAlignment = Alignment.Center) {
        Text(footer, fontSize = (15 * scale).sp)
    }
}
