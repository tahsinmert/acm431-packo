package com.kargoroo.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
 * Backend'de şifre yenileme yok: kod gönderilmez ve şifre değişmez.
 * Ekranlar bunu kullanıcıya açıkça söyler.
 */

private const val CodeLength = 5

@Composable
internal fun Frame.ForgotPassword(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var mail by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }

    Label("Forgot Password", 20, 95, 372, 26, center = true)
    Field("Student Mail", 287, mail) { mail = it }
    Field("Student Number", 369, number) { number = it }
    // Maskotun elleri kutunun üstüne geldiği için kutulardan sonra çiziliyor.
    Art(R.drawable.forgot_mascot, 117, 190, 181, 109)
    Action("Continue", 618, x = 47, width = 319, size = 18) {
        if (mail.isBlank() || number.isBlank()) notice("Please complete all fields.")
        else {
            notice("Password reset is not connected yet, so no code is sent. This is a preview.")
            navigate(Screen.Verification)
        }
    }
    LogInFooter(navigate)
}

@Composable
internal fun Frame.Verification(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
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
        Box(card(61 + index * 61, 263, 47, 80))
        Label(code.getOrNull(index)?.toString().orEmpty(), 61 + index * 61, 286, 47, 26, center = true)
    }

    val resend = buildAnnotatedString {
        withStyle(SpanStyle(color = Color.Black, fontWeight = FontWeight.Light)) { append("Didn’t receive a code?  ") }
        withStyle(SpanStyle(color = Blue, fontWeight = FontWeight.SemiBold)) { append("Resend.") }
    }
    Box(area(56, 388, 300, 28).clickable { notice("No code can be sent yet.") },
        contentAlignment = Alignment.Center) {
        Text(resend, fontSize = (15 * scale).sp, textAlign = TextAlign.Center)
    }

    Action("Continue", 618, x = 47, width = 319, size = 18) {
        if (code.length < CodeLength) notice("Enter the 5 digit code.")
        else navigate(Screen.NewPassword)
    }
    LogInFooter(navigate)
}

@Composable
internal fun Frame.NewPassword(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    Label("New Password", 20, 95, 372, 26, center = true)
    Field("Password", 287, password, hint = "Enter new password") { password = it }
    Field("Password", 369, confirm, hint = "Confirm Password") { confirm = it }
    Art(R.drawable.password_hands, 93, 264, 215, 42)
    Action("Continue", 618, x = 47, width = 319, size = 18) {
        when {
            password.isBlank() || confirm.isBlank() -> notice("Please complete all fields.")
            password != confirm -> notice("The passwords do not match.")
            else -> {
                notice("Password reset is not connected yet. Your password has not changed.")
                navigate(Screen.Login)
            }
        }
    }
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
