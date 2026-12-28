package com.packo.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PackoApp() }
    }
}

// Renkler Figma tasarımından.
internal val Blue = Color(0xFF597FF3)
private val Gray = Color(0xFF57585D)
private val White = Color.White
private val Hint = Color(0xFFB3C6FF)
private val Navy = Color(0xFF021C6D)
private val Green = Color(0xFF7FF359)
private val Pink = Color(0xFFFF8888)
@OptIn(ExperimentalTextApi::class)
internal val Inter = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(listOf(FontWeight.Bold, FontWeight.Black).map { weight ->
        Font(R.font.inter_variable, weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    })
} else {
    FontFamily.SansSerif
}

private fun Modifier.mirror() = scale(scaleX = -1f, scaleY = 1f)

internal enum class Screen { Welcome, Login, SignUp, Menu, Request, Offer, Waiting, Match, EnterDetails, PackageDetails, Profile, Settings, Help, Faq, ForgotPassword, Verification, NewPassword,
    WaitPickup, TakePhoto, ConfirmPhoto, CancelMatch, CancelReason, MatchCancelled,
    RequestMeeting, WaitMeeting, MeetingRequest, RequestChange, MeetingConfirmed, MeetingSoon,
    ShowQr, ScanQr, PackageReceived, PackageDelivered,
    ParcelHistory, Standing, CommunityRules, OutOfCredits, MissedMeeting, CollectingPaused,
    Suspended, Closed, Report, ReportStatus, TellSide, CreditException, Appeal }

private val accountScreens = setOf(Screen.Menu, Screen.Profile, Screen.Settings, Screen.ParcelHistory,
    Screen.Standing, Screen.OutOfCredits, Screen.MissedMeeting, Screen.CollectingPaused, Screen.Suspended,
    Screen.Closed, Screen.Help, Screen.Report, Screen.ReportStatus, Screen.TellSide, Screen.CreditException, Screen.Appeal)
// Figma "Smart Animate": 0,3 sn ease-in-out sayfa geçişi.
private const val PageFadeMillis = 300
// Alt menünün bir önceki sekmesi; tümsek oradan yeni sekmeye kayar.
private var lastNavTab = -1
private const val MascotLoopMillis = 1050

@Composable
private fun PackoApp(initialScreen: Screen = Screen.Welcome) {
    val context = LocalContext.current
    val recoveryStore = remember(context) {
        PickupRecoveryStore(context)
    }
    // ÜYE 1 — Kayıtlı oturum varsa giriş ekranı atlanır.
    val sessionStore = remember(context) { SessionStore(context) }
    val saved = remember { sessionStore.load() }
    val savedPickup = remember {
        saved?.let { runCatching { recoveryStore.load(it.studentNumber) }.getOrNull() }
    }
    var screen by remember {
        mutableStateOf(if (saved == null) initialScreen else screenAfterLogin(savedPickup))
    }
    var pickupRole by rememberSaveable { mutableStateOf(Screen.Request) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(saved?.token) }
    var loggingIn by remember { mutableStateOf(false) }
    var activeAccount by remember {
        mutableStateOf(saved?.studentNumber)
    }
    var submission by remember {
        mutableStateOf(savedPickup)
    }
    var submitting by remember { mutableStateOf(false) }
    var currentMatch by remember {
        mutableStateOf<PickupMatch?>(null)
    }
    var pollMessage by remember {
        mutableStateOf("Searching for a match...")
    }
    var pollRetry by remember { mutableStateOf(0) }
    var parcelPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var cancelFrom by rememberSaveable { mutableStateOf(Screen.Match) }
    var meeting by remember { mutableStateOf(MeetingPlan()) }
    // Teslim sonunda paketi getiren QR gösterir, paket sahibi okutur.
    var helperFlow by rememberSaveable { mutableStateOf(false) }
    var changeFrom by rememberSaveable { mutableStateOf(Screen.MeetingRequest) }
    var historyFrom by rememberSaveable { mutableStateOf(Screen.Profile) }
    var rulesFrom by rememberSaveable { mutableStateOf(Screen.Standing) }
    var reportKind by rememberSaveable { mutableStateOf(0) }
    // Doğrulama ekranı hem kayıt hem parola sıfırlama için kullanılır.
    var codeEmail by rememberSaveable { mutableStateOf("") }
    var codeNumber by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var registration by remember { mutableStateOf<org.json.JSONObject?>(null) }

    val endSession = {
        sessionStore.clear()
        token = null
        activeAccount = null
        submission = null
        currentMatch = null
        parcelPhoto = null
        meeting = MeetingPlan()
    }

    val api = remember {
        PackoApi { expiredToken: String ->
            if (token == expiredToken) {
                endSession()
                screen = Screen.Login
                notice = "Session expired. Please log in again."
            }
        }
    }

    // Erişim token'ı bir saat geçerli; yenileme token'ı ile sessizce uzatılır.
    api.renew = renew@{ _ ->
        val stored = sessionStore.load() ?: return@renew null
        if (stored.refresh.isEmpty()) return@renew null
        try {
            val next = api.tokens("/auth/refresh", org.json.JSONObject().put("refreshToken", stored.refresh))
            sessionStore.save(stored.copy(token = next.access, refresh = next.refresh))
            next.access
        } catch (e: PackoApiException) {
            if (e.statusCode == 401) null else throw e
        }
    }

    val account = remember(token) {
        token?.let { AccountState(api, it, scope) { message -> notice = message } }
    }

    val navigate: (Screen) -> Unit = {
        if (!submitting) {
            // Geri dönüşü açıldığı yere göre değişen ekranlar.
            if (it == Screen.ParcelHistory && screen != it) historyFrom = screen
            if (it == Screen.CommunityRules && screen != it) rulesFrom = screen
            val operation = submission
            screen = if (it == Screen.Request || it == Screen.Offer) {
                when {
                    operation?.entryId != null -> Screen.Waiting
                    operation != null -> if (operation.offer) Screen.Offer else Screen.Request
                    else -> it
                }
            } else it
        }
    }

    val onSubmit: (Boolean, String) -> Unit = submit@{ offer, carrierId ->
        val sessionToken = token
        val account = activeAccount
        if (sessionToken == null || account == null) {
            navigate(Screen.Login)
            return@submit
        }
        if (submitting) return@submit

        val previous = submission
        if (previous != null &&
            (previous.offer != offer || previous.carrierId != carrierId)
        ) {
            notice = "Finish your current pickup operation first."
            return@submit
        }

        if (previous?.entryId != null) {
            notice = "Your pickup operation has already been created."
            return@submit
        }

        val operation = previous ?: SavedPickup(
            offer, carrierId,
            java.util.UUID.randomUUID().toString(),
            null, System.currentTimeMillis()
        )

        val age = System.currentTimeMillis() - operation.createdAt
        if (age < 0 || age >= 24 * 60 * 60 * 1000L) {
            submitting = true

            scope.launch {
                try {
                    val entries = api.activeEntries(
                        sessionToken, offer, carrierId
                    )

                    if (token != sessionToken) return@launch

                    if (entries.isEmpty()) {
                        if (recoveryStore.clear(account)) {
                            submission = null
                            currentMatch = null
                            notice = "No active pickup found. Select a company and try again."
                        } else {
                            notice = "Unable to reset recovery information."
                        }
                    } else {
                        val recovered = operation.copy(
                            entryId = entries.first()
                        )

                        if (recoveryStore.save(account, recovered)) {
                            submission = recovered
                            currentMatch = null
                            screen = Screen.Waiting
                            notice = if (entries.size > 1)
                                "Multiple active pickups found. Resuming the newest one."
                            else "Existing active pickup recovered."
                        } else {
                            notice = "Unable to save recovery information."
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (token == sessionToken) {
                        notice = errorMessage(e, "Recovery failed. Please retry.")
                    }
                } finally {
                    submitting = false
                }
            }

            return@submit
        }

        if (!recoveryStore.save(account, operation)) {
            notice = "Unable to save recovery information."
            return@submit
        }

        submission = operation
        submitting = true

        scope.launch {
            try {
                val id = api.createEntry(
                    sessionToken, offer, carrierId, operation.key
                )
                val completed = operation.copy(entryId = id)
                val saved = recoveryStore.save(account, completed)
                if (token != sessionToken) return@launch
                submission = completed
                if (!saved) {
                    notice = "Unable to save recovery information."
                }
                pickupRole = if (offer) Screen.Offer else Screen.Request
                currentMatch = null
                screen = Screen.Waiting
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is PackoApiException && e.statusCode == 401) {
                    // The API client has already handled session expiration.
                } else if (e is PackoApiException &&
                    e.statusCode in listOf(400, 403, 409)) {
                    when (e.code) {
                        "NO_CREDITS" -> screen = Screen.OutOfCredits
                        "COLLECTING_PAUSED" -> screen = Screen.CollectingPaused
                        "ACCOUNT_SUSPENDED" -> screen = Screen.Suspended
                    }
                    recoveryStore.clear(account)
                    if (token == sessionToken) {
                        submission = null
                        notice = errorMessage(
                            e, "Request rejected. Please select a company again."
                        )
                    }
                } else {
                    notice = errorMessage(e, "Submission failed. Please retry.")
                }
            } finally {
                submitting = false
            }
        }
    }
    val onLogin: (String, String) -> Unit = { studentNumber, password ->
        if (!loggingIn) {
            loggingIn = true
            scope.launch {
                try {
                    val tokens = api.login(studentNumber, password)
                    val accessToken = tokens.access
                    if (screen == Screen.Login) {
                        val restored = recoveryStore.load(studentNumber)
                        activeAccount = studentNumber
                        submission = restored
                        currentMatch = null
                        token = accessToken
                        sessionStore.save(Session(accessToken, studentNumber, tokens.refresh))
                        screen = screenAfterLogin(restored)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (screen == Screen.Login) {
                        notice = loginErrorMessage(e)
                    }
                } finally {
                    loggingIn = false
                }
            }
        }
    }
    // Hesapla ilgili ekranlardan biri açıldığında güncel veriyi çeker.
    LaunchedEffect(screen, account) {
        val state = account ?: return@LaunchedEffect
        if (screen in accountScreens) state.load(screen)
        if (screen == Screen.Menu) when (state.standing?.state) {
            "SUSPENDED" -> screen = Screen.Suspended
            "CLOSED" -> screen = Screen.Closed
        }
    }

    // Kayıt, doğrulama ve parola istekleri. Kod gelince doğrulama ekranı açılır.
    val accountCall: (suspend () -> Unit) -> Unit = { block ->
        if (!loggingIn) {
            loggingIn = true
            scope.launch {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = errorMessage(e, "Something went wrong. Please try again.")
                } finally {
                    loggingIn = false
                }
            }
        }
    }
    val requestCode: () -> Unit = {
        accountCall {
            val signUp = registration
            val devCode = if (signUp != null) api.requestCode("/auth/register", signUp)
            else api.requestCode("/auth/password/forgot", org.json.JSONObject().put("email", codeEmail))
            screen = Screen.Verification
            if (devCode != null) notice = "Development code: $devCode"
        }
    }
    val onSignUp: (List<String>) -> Unit = { values ->
        codeEmail = values[2].trim()
        codeNumber = values[3].trim()
        registration = org.json.JSONObject()
            .put("firstName", values[0].trim()).put("lastName", values[1].trim())
            .put("email", codeEmail).put("studentNumber", codeNumber).put("password", values[4])
        requestCode()
    }
    val onCode: (String) -> Unit = { entered ->
        if (registration == null) {
            code = entered
            screen = Screen.NewPassword
        } else accountCall {
            val tokens = api.tokens("/auth/verify", org.json.JSONObject().put("email", codeEmail).put("code", entered))
            registration = null
            activeAccount = codeNumber
            token = tokens.access
            sessionStore.save(Session(tokens.access, codeNumber, tokens.refresh))
            screen = Screen.Menu
        }
    }
    val onNewPassword: (String) -> Unit = { password ->
        accountCall {
            api.send("POST", "/auth/password/reset", body = org.json.JSONObject()
                .put("email", codeEmail).put("code", code).put("newPassword", password))
            screen = Screen.Login
            notice = "Your password has been changed. Log in with the new one."
        }
    }

    LaunchedEffect(screen, token, submission?.entryId, pollRetry) {
        if (screen != Screen.Waiting) return@LaunchedEffect
        val sessionToken = token ?: return@LaunchedEffect
        val operation = submission ?: return@LaunchedEffect
        val id = operation.entryId ?: return@LaunchedEffect

        var failures = 0
        pollMessage = "Searching for a match..."

        while (true) {
            try {
                val status = try {
                    api.getEntryStatus(
                        sessionToken, operation.offer, id
                    )
                } catch (e: PackoApiException) {
                    if (e.statusCode != 404) throw e

                    if (token != sessionToken)
                        return@LaunchedEffect

                    val account = activeAccount
                        ?: return@LaunchedEffect

                    if (!recoveryStore.clear(account)) {
                        pollMessage = "Recovery reset failed. Tap Check now."
                        return@LaunchedEffect
                    }

                    submission = null
                    currentMatch = null
                    notice = "Your previous pickup is no longer available."
                    screen = Screen.Menu
                    return@LaunchedEffect
                }

                if (status.status == "CANCELLED") {
                    activeAccount?.let { recoveryStore.clear(it) }
                    submission = null
                    currentMatch = null
                    notice = "This pickup operation has been cancelled."
                    screen = Screen.Menu
                    return@LaunchedEffect
                }

                if (status.status == "MATCHED") {
                    val matchId = status.matchId
                        ?: error("Missing match ID")
                    val match = api.getMatch(sessionToken, matchId)

                    if (match.viewerRole != "REQUESTER" &&
                        match.viewerRole != "HELPER") {
                        error("Invalid match role")
                    }

                    if (match.status == "DELIVERED" ||
                        match.status == "CANCELLED") {
                        activeAccount?.let { recoveryStore.clear(it) }
                        submission = null
                        currentMatch = null
                        notice = "Your previous pickup operation has ended."
                        screen = Screen.Menu
                        return@LaunchedEffect
                    }

                    currentMatch = match
                    screen = Screen.Match
                    return@LaunchedEffect
                }

                pollMessage = "Waiting for a match..."
                failures = 0

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures++

                if (failures >= 3) {
                    pollMessage = "Connection interrupted. Tap Check now."
                    return@LaunchedEffect
                }

                pollMessage = "Connection interrupted. Retrying..."
            }

            kotlinx.coroutines.delay(3000)
        }
    }

    // Oturum açıkken menüde geri tuşu çıkış yapmaz, uygulamadan çıkar.
    BackHandler(screen != Screen.Welcome && !(screen == Screen.Menu && token != null)) {
        if (submitting) return@BackHandler
        screen = when (screen) {
            Screen.Login, Screen.SignUp -> Screen.Welcome
            Screen.Menu -> Screen.Welcome
            Screen.Request, Screen.Offer -> Screen.Menu
            Screen.Waiting, Screen.Match -> Screen.Menu
            Screen.EnterDetails, Screen.PackageDetails -> Screen.Match
            Screen.Profile -> Screen.Menu
            Screen.Settings -> Screen.Profile
            Screen.Help -> Screen.Menu
            Screen.Faq -> Screen.Help
            Screen.ForgotPassword -> Screen.Login
            Screen.Verification -> Screen.ForgotPassword
            Screen.NewPassword -> Screen.Verification
            Screen.Welcome -> Screen.Welcome
            Screen.WaitPickup -> Screen.EnterDetails
            Screen.TakePhoto -> Screen.PackageDetails
            Screen.ConfirmPhoto -> Screen.WaitPickup
            Screen.CancelMatch -> cancelFrom
            Screen.CancelReason -> Screen.CancelMatch
            Screen.MatchCancelled -> Screen.Menu
            Screen.RequestMeeting -> Screen.TakePhoto
            Screen.WaitMeeting -> Screen.ConfirmPhoto
            Screen.MeetingRequest -> Screen.WaitMeeting
            Screen.RequestChange -> changeFrom
            Screen.MeetingConfirmed -> if (helperFlow) Screen.RequestMeeting else Screen.MeetingRequest
            Screen.MeetingSoon -> Screen.MeetingConfirmed
            Screen.ShowQr, Screen.ScanQr -> Screen.MeetingSoon
            Screen.PackageReceived, Screen.PackageDelivered -> Screen.Menu
            Screen.ParcelHistory -> historyFrom
            Screen.Standing -> Screen.Profile
            Screen.CommunityRules -> rulesFrom
            Screen.OutOfCredits, Screen.MissedMeeting, Screen.CollectingPaused,
            Screen.Suspended, Screen.Closed -> Screen.Standing
            Screen.Report, Screen.ReportStatus, Screen.TellSide,
            Screen.CreditException, Screen.Appeal -> Screen.Help
        }
    }
    val dark = isSystemInDarkTheme()
    if (darkMode != dark) darkMode = dark
    MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Page)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Page).safeDrawingPadding()) {
            val width = maxWidth.coerceAtMost(500.dp)
            val scale = width.value / 412f
            val verticalScale = (maxHeight.value / 917f).coerceIn(scale * 0.88f, scale)
            val frame = Frame(scale, verticalScale)
            val cancel = {
                cancelFrom = screen
                screen = Screen.CancelMatch
            }
            // "Request Change" birkaç ekrandan açılır; geri tuşu geldiği yere döner.
            val meetingNavigate: (Screen) -> Unit = {
                if (it == Screen.RequestChange) changeFrom = screen
                navigate(it)
            }
            AnimatedContent(
                targetState = screen,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    // Yeni sayfa eskisinin üstünde belirir; ortak öğeler solmaz.
                    fadeIn(tween(PageFadeMillis, easing = EaseInOut)) togetherWith
                        ExitTransition.KeepUntilTransitionsFinished
                },
                label = "Packo screen",
            ) { shown ->
                val scroll = rememberScrollState()
                Box(Modifier.fillMaxSize().background(Page).verticalScroll(scroll), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.width(width).height((917 * verticalScale).dp).clipToBounds()) {
                        CompositionLocalProvider(LocalAccount provides account) { with(frame) {
                            when (shown) {
                                Screen.Welcome -> Welcome(navigate)
                                Screen.Login -> Account(false, navigate, loggingIn, onLogin, onSignUp) { notice = it }
                                Screen.SignUp -> Account(true, navigate, loggingIn, onLogin, onSignUp) { notice = it }
                                Screen.Menu -> Menu(navigate) { notice = it }
                                Screen.Profile -> Profile(activeAccount, navigate, {
                                    if (!submitting) {
                                        val refresh = sessionStore.load()?.refresh
                                        if (!refresh.isNullOrEmpty()) scope.launch {
                                            runCatching {
                                                api.send("POST", "/auth/logout",
                                                    body = org.json.JSONObject().put("refreshToken", refresh))
                                            }
                                        }
                                        endSession()
                                        screen = Screen.Welcome
                                    }
                                }) { notice = it }
                                Screen.Settings -> Settings(navigate) { notice = it }
                                Screen.Help -> HelpCenter(navigate, {
                                    reportKind = it
                                    navigate(Screen.Report)
                                }) { notice = it }
                                Screen.Faq -> Faq(navigate) { notice = it }
                                Screen.ForgotPassword -> ForgotPassword({
                                    registration = null
                                    codeEmail = it
                                    requestCode()
                                }, navigate) { notice = it }
                                Screen.Verification -> Verification(requestCode, onCode, navigate) { notice = it }
                                Screen.NewPassword -> NewPassword(onNewPassword) { notice = it }
                                Screen.Request, Screen.Offer -> Pickup(shown == Screen.Offer, navigate, api, token,
                                    submission, submitting, onSubmit) { notice = it }
                                Screen.Waiting -> Waiting(
                                    pollMessage, navigate,
                                    { pollRetry++ }
                                ) { notice = it }
                                Screen.Match -> Match(navigate, currentMatch, {
                                    when (currentMatch?.viewerRole) {
                                        "REQUESTER" -> navigate(Screen.EnterDetails)
                                        "HELPER" -> navigate(Screen.PackageDetails)
                                        else -> notice = "Match information unavailable."
                                    }
                                }, cancel) { notice = it }
                                Screen.EnterDetails, Screen.PackageDetails ->
                                    Details(
                                        shown == Screen.EnterDetails,
                                        navigate, api, token, currentMatch, cancel
                                    ) { notice = it }
                                Screen.WaitPickup -> WaitPickup({
                                    if (it == Screen.ConfirmPhoto) helperFlow = false
                                    navigate(it)
                                }) { notice = it }
                                Screen.TakePhoto -> TakePhoto(parcelPhoto, { parcelPhoto = it }, {
                                    if (it == Screen.RequestMeeting) helperFlow = true
                                    navigate(it)
                                }) { notice = it }
                                Screen.ConfirmPhoto -> ConfirmPhoto(parcelPhoto, navigate) { notice = it }
                                Screen.CancelMatch -> CancelMatch(
                                    { navigate(Screen.CancelReason) }, { screen = cancelFrom }, navigate
                                ) { notice = it }
                                Screen.CancelReason -> CancelReason({
                                    screen = Screen.MatchCancelled
                                    if (currentMatch != null) {
                                        notice = "Preview only: the server has not cancelled this match yet."
                                    }
                                }, { screen = Screen.CancelMatch }, navigate) { notice = it }
                                Screen.MatchCancelled -> MatchCancelled(navigate) { notice = it }
                                Screen.WaitMeeting -> WaitMeeting(navigate) { notice = it }
                                Screen.RequestMeeting -> RequestMeeting({
                                    meeting = it
                                    navigate(Screen.MeetingConfirmed)
                                }, navigate) { notice = it }
                                Screen.MeetingRequest -> MeetingRequest(meeting, meetingNavigate) { notice = it }
                                Screen.RequestChange -> RequestChange({
                                    meeting = it
                                    navigate(Screen.MeetingRequest)
                                }, meeting, navigate) { notice = it }
                                Screen.MeetingConfirmed -> MeetingConfirmed(meeting, meetingNavigate) { notice = it }
                                Screen.MeetingSoon -> MeetingSoon({
                                    navigate(if (helperFlow) Screen.ShowQr else Screen.ScanQr)
                                }, meetingNavigate) { notice = it }
                                Screen.ShowQr -> ShowQr(navigate) { notice = it }
                                Screen.ScanQr -> ScanQr(navigate) { notice = it }
                                Screen.PackageReceived -> PackageReceived(navigate) { notice = it }
                                Screen.PackageDelivered -> PackageDelivered(navigate) { notice = it }
                                Screen.ParcelHistory -> ParcelHistory({ screen = historyFrom }, navigate) { notice = it }
                                Screen.Standing -> Standing(navigate) { notice = it }
                                Screen.CommunityRules -> CommunityRules({ screen = rulesFrom }, navigate) { notice = it }
                                Screen.OutOfCredits -> OutOfCredits(navigate) { notice = it }
                                Screen.MissedMeeting -> MissedMeeting(navigate) { notice = it }
                                Screen.CollectingPaused -> CollectingPaused(navigate) { notice = it }
                                Screen.Suspended -> Suspended(navigate) { notice = it }
                                Screen.Closed -> Closed(navigate) { notice = it }
                                Screen.Report -> Report(reportKind, navigate) { notice = it }
                                Screen.ReportStatus -> ReportStatus(navigate) { notice = it }
                                Screen.TellSide -> TellSide(navigate) { notice = it }
                                Screen.CreditException -> CreditException(navigate) { notice = it }
                                Screen.Appeal -> Appeal(navigate) { notice = it }
                            }
                        } }
                    }
                }
            }
        }
        notice?.let { message ->
            AlertDialog(
                onDismissRequest = { notice = null },
                title = { Text("Packo") },
                text = { Text(message) },
                confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } },
            )
        }
    }
}

// Girişten (veya kayıtlı oturumdan) sonra yarım kalan işleme geri döner.
private fun screenAfterLogin(pickup: SavedPickup?): Screen = when {
    pickup == null -> Screen.Menu
    pickup.entryId != null -> Screen.Waiting
    pickup.offer -> Screen.Offer
    else -> Screen.Request
}

internal class Frame(val scale: Float, val verticalScale: Float) {
    fun area(x: Number, y: Number, width: Number, height: Number) = Modifier
        .offset((x.toFloat() * scale).dp, (y.toFloat() * verticalScale).dp)
        .size((width.toFloat() * scale).dp, (height.toFloat() * scale).dp)

    @Composable
    fun Label(text: String, x: Int, y: Int, width: Int, size: Int, color: Color = Blue,
              weight: FontWeight = FontWeight.Bold, center: Boolean = false) {
        Text(
            text, Modifier.offset((x * scale).dp, (y * verticalScale).dp).width((width * scale).dp),
            color = color, fontSize = (size * scale).sp, fontWeight = weight,
            fontFamily = if (weight >= FontWeight.Bold && size != 48) Inter else FontFamily.SansSerif,
            letterSpacing = 0.sp,
            lineHeight = (size * 1.2f * scale).sp,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
        )
    }

    @Composable
    fun Art(id: Int, x: Int, y: Int, width: Int, height: Int, mirror: Boolean = false) {
        val position = area(x, y, width, height)
        Image(painterResource(id), null, if (mirror) position.then(Modifier.mirror()) else position,
            contentScale = ContentScale.FillBounds)
    }

    /** Figma'dan alınan ikon; verilen kutuya oranını bozmadan yerleşir. */
    @Composable
    fun Icon(id: Int, x: Number, y: Number, size: Number, tint: Color? = null) {
        Image(painterResource(id), null, area(x, y, size, size), colorFilter = tint?.let { ColorFilter.tint(it) })
    }

    @Composable
    fun Action(text: String, y: Int, shadow: Boolean = false, x: Int = 77, width: Int = 259, size: Int = 16,
               action: () -> Unit) {
        val shape = RoundedCornerShape((13 * scale).dp)
        Box(area(x, y, width, 57).then(if (shadow) Modifier.shadow(3.dp, shape) else Modifier)
            .clip(shape).background(Blue).clickable(role = Role.Button, onClick = action),
            contentAlignment = Alignment.Center) {
            Text(text, color = White, fontSize = (size * scale).sp, fontWeight = FontWeight.Bold, fontFamily = Inter, letterSpacing = 0.sp)
        }
    }

    fun card(x: Int, y: Int, w: Int, h: Int, fill: Color = Surface, radius: Int = 13,
             shadow: Boolean = false): Modifier {
        val shape = RoundedCornerShape((radius * scale).dp)
        return area(x, y, w, h).then(if (shadow) Modifier.shadow(2.dp, shape) else Modifier)
            .clip(shape).background(fill).border(0.5.dp, Blue, shape)
    }

    @Composable
    fun Field(label: String, y: Int, value: String, x: Int = 47, width: Int = 319, height: Int = 57,
              hint: String = label, hintColor: Color = Blue, hintWeight: FontWeight = FontWeight.Light,
              shadow: Boolean = false, hintSize: Int = 16, update: (String) -> Unit) {
        val password = label == "Password"
        BasicTextField(
            value = value, onValueChange = update, singleLine = true,
            modifier = card(x, y, width, height, shadow = shadow),
            textStyle = TextStyle(color = Blue, fontSize = (16 * scale).sp),
            keyboardOptions = KeyboardOptions(keyboardType = when (label) {
                "Password" -> KeyboardType.Password
                "Student Mail" -> KeyboardType.Email
                "Student Number" -> KeyboardType.Number
                else -> KeyboardType.Text
            }),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { input ->
                Box(Modifier.fillMaxSize().padding(horizontal = (13 * scale).dp),
                    contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, color = hintColor, fontWeight = hintWeight,
                        fontSize = (hintSize * scale).sp, maxLines = 1)
                    input()
                }
            },
        )
    }

    @Composable
    fun LockIcon(x: Int, y: Int, color: Color) {
        Canvas(area(x, y, 16, 18)) {
            val line = Stroke(width = size.width / 9, cap = StrokeCap.Round)
            drawRoundRect(color, Offset(line.width / 2, size.height * 0.45f),
                Size(size.width - line.width, size.height * 0.52f), CornerRadius(line.width), style = line)
            drawArc(color, 180f, 180f, false, Offset(size.width * 0.22f, line.width / 2),
                Size(size.width * 0.56f, size.height * 0.5f), style = line)
            drawLine(color, Offset(size.width * 0.22f, size.height * 0.26f),
                Offset(size.width * 0.22f, size.height * 0.45f), line.width)
            drawLine(color, Offset(size.width * 0.78f, size.height * 0.26f),
                Offset(size.width * 0.78f, size.height * 0.45f), line.width)
        }
    }

    @Composable
    fun CheckBoxIcon(x: Int, y: Int, checked: Boolean) {
        val shape = RoundedCornerShape((2 * scale).dp)
        Box(area(x, y, 18, 18).then(if (checked) Modifier.background(Blue, shape) else Modifier.border(2.dp, Blue, shape)),
            contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = White, fontSize = (13 * scale).sp, lineHeight = (14 * scale).sp)
        }
    }

    @Composable
    fun Link(text: String, y: Int, color: Color = Blue, action: () -> Unit) {
        Box(area(56, y, 300, 28).clickable(onClick = action), contentAlignment = Alignment.Center) {
            Text(text, color = color, fontSize = (15 * scale).sp, letterSpacing = 0.sp)
        }
    }

    @Composable
    fun Navigation(navigate: (Screen) -> Unit, notice: (String) -> Unit, active: Int = 0) {
        Box(area(0, 857, 412, 60).background(Blue, RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)))
        val icons = listOf(R.drawable.nav_home, R.drawable.nav_parcel, R.drawable.nav_help, R.drawable.nav_profile)
        val labels = listOf("Home", "Parcel history", "Help", "Profile")
        // Figma'daki ikon merkezleri.
        val centers = listOf(50, 155, 258, 361)
        // Figma "Gentle" yayı (stiffness 100, damping 15).
        val from = remember { if (lastNavTab < 0) active else lastNavTab }
        val progress = remember { Animatable(if (from == active) 1f else 0f) }
        LaunchedEffect(active) {
            lastNavTab = active
            progress.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 100f))
        }
        val p = progress.value
        fun between(a: Int, b: Int) = a + (b - a) * p
        fun wave(tab: Int) = centers[tab] - if (tab == 0) 47 else 52
        Image(painterResource(R.drawable.nav_wave), null,
            area(between(wave(from), wave(active)), 840, 100, 46), contentScale = ContentScale.FillBounds)
        if (active != 0 || from != 0) {
            Box(area(between(centers[from], centers[active]) - 21, 855, 42, 42).background(Blue, CircleShape))
        }
        icons.forEachIndexed { index, icon ->
            val raised = when {
                index == active -> if (from == active) 1f else p
                index == from -> 1f - p
                else -> 0f
            }
            val centerY = 887f - 15f * raised
            Box(area(centers[index] - 28, centerY - 20, 56, 41).clickable(role = Role.Button) {
                when (index) {
                    0 -> navigate(Screen.Menu)
                    2 -> navigate(Screen.Help)
                    3 -> navigate(Screen.Profile)
                    else -> navigate(Screen.ParcelHistory)
                }
            }, contentAlignment = Alignment.Center) {
                Image(painterResource(icon), labels[index], Modifier.size((25 * scale).dp))
            }
        }
    }
}

@Composable
private fun Frame.Welcome(navigate: (Screen) -> Unit) {
    val resources = LocalContext.current.resources
    val poses = remember(resources) {
        val sheet = BitmapFactory.decodeResource(resources, R.drawable.welcome_mascot_sheet)
        listOf(
            Bitmap.createBitmap(sheet, 33, 39, 422, 538).asImageBitmap(),
            Bitmap.createBitmap(sheet, 554, 54, 392, 545).asImageBitmap(),
            Bitmap.createBitmap(sheet, 1052, 80, 413, 543).asImageBitmap(),
        )
    }
    val pose by rememberInfiniteTransition(label = "Welcome mascot").animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = MascotLoopMillis
            0f at 220
            1f at 380
            2f at 550
            1f at 730
            0f at 900
        }),
        label = "Figma mascot pose",
    )
    Label("HELLO!", 32, 68, 220, 36, weight = FontWeight.Black)
    Label("Welcome to Packo", 32, 117, 250, 20, if (darkMode) OnPage else Gray, FontWeight.Medium)
    Image(poses[pose.roundToInt()], null, area(-56, 188, 298, 380), contentScale = ContentScale.FillBounds)
    Action("Log In", 663, shadow = true, x = 47, width = 319, size = 18) { navigate(Screen.Login) }
    Action("Sign Up", 742, shadow = true, x = 47, width = 319) { navigate(Screen.SignUp) }
}

@Composable
private fun Frame.Account(signUp: Boolean, navigate: (Screen) -> Unit, loggingIn: Boolean, onLogin: (String, String) -> Unit, onSignUp: (List<String>) -> Unit, notice: (String) -> Unit) {
    val labels = if (signUp) listOf("Name", "Surname", "Student Mail", "Student Number", "Password")
        else listOf("Student Number", "Password")
    val fields = remember { mutableStateListOf(*Array(labels.size) { "" }) }
    Label(if (signUp) "Create an Account" else "Welcome Back", 12, if (signUp) 78 else 68, 388, 26, center = true)
    labels.forEachIndexed { index, label ->
        val y = if (signUp) 279 + index * 82 else 236 + index * 82
        Field(label, y, fields[index], shadow = signUp && index == 0) { fields[index] = it }
    }
    if (signUp) Art(R.drawable.signup_mascot, 139, 176, 142, 112)
    else Art(R.drawable.login_mascot, 118, 144, 178, 104)
    Action(if (signUp) "Sign Up" else "Log In", 721, shadow = signUp,
        x = if (signUp) 41 else 52, width = if (signUp) 319 else 309, size = 18) {
        if (fields.any { it.isBlank() }) {
            notice("Please complete all fields.")
        } else if (signUp) {
            notice("Registration is not connected yet.")
        } else if (!loggingIn) {
            // Klavyenin sona eklediği boşluk girişi bozmasın.
            onLogin(fields[0].trim(), fields[1])
        }
    }
    if (!signUp) Link("Forgot your password?", 781, if (darkMode) Coral else Color.Black) { navigate(Screen.ForgotPassword) }
    val footer = buildAnnotatedString {
        withStyle(SpanStyle(color = OnPage)) {
            append(if (signUp) "Already have an account?  " else "Don’t have an account?  ")
        }
        withStyle(SpanStyle(color = Blue, fontWeight = FontWeight.SemiBold)) {
            append(if (signUp) "Log In." else "Sign Up.")
        }
    }
    Box(area(56, if (signUp) 795 else 826, 300, 28).clickable {
        navigate(if (signUp) Screen.Login else Screen.SignUp)
    }, contentAlignment = Alignment.Center) {
        Text(footer, fontSize = (15 * scale).sp, letterSpacing = 0.sp)
    }
}

@Composable
internal fun Frame.Menu(navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    val account = LocalAccount.current
    Label("Hi ${if (account == null) "Msjus" else account.profile?.firstName.orEmpty()}!", 27, 91, 365, 52)
    Label("What would you like to do today?", 32, 157, 360, 15, Blue, FontWeight.Light)
    Art(R.drawable.menu_mascot, 238, 196, 127, 163)
    Box(card(19, 302, 179, 153, Blue, radius = 12, shadow = true).clickable { navigate(Screen.Request) })
    Box(card(217, 302, 179, 153, radius = 12).clickable { navigate(Screen.Offer) })
    Label("Request\nA Pick Up", 38, 322, 151, 24, White)
    Label("Can’t collect your package?\nFind a student to help.", 38, 393, 154, 12, White, FontWeight.Light)
    Label("Collect\nPackage", 238, 322, 148, 24)
    Label("See pick up requests and\nhelp fellow students.", 240, 393, 148, 12, Blue, FontWeight.Light)
    Art(R.drawable.menu_hand, 314, 229, 88, 84)
    Label("My Requests", 19, 515, 230, 22)
    Label("›", 373, 505, 24, 32)
    Box(area(19, 505, 375, 46).clickable(role = Role.Button, onClickLabel = "Parcel history") {
        navigate(Screen.ParcelHistory)
    })
    val rows = if (account == null) listOf(
        Triple("DHL", "Picked up by the collector.", "In Progress"),
        Triple("HepsiJet", "Collected • 12 Oct 2026", "Collected"),
        Triple("Aras Kargo", "Delivered • 08 Sep 2026", "Delivered"),
    ) else (account.entries.map {
        val what = if (it.kind == "REQUEST") "Your request" else "Your offer"
        Triple(it.carrier, "$what • ${formatTime(it.createdAt, "d MMM yyyy")}",
            if (it.status == "OPEN") "Waiting" else "In Progress")
    } + account.history.filter { it.status == "DELIVERED" || it.status == "CANCELLED" }.map {
        val status = if (it.status == "DELIVERED") "Delivered" else "Cancelled"
        Triple(it.carrier, "$status • ${formatTime(it.updatedAt, "d MMM yyyy")}", status)
    }).take(3)
    if (account != null && rows.isEmpty()) Label("No requests yet.", 19, 575, 300, 14, Blue, FontWeight.Light)
    rows.forEachIndexed { index, (carrier, summary, status) ->
        val y = 562 + index * 90
        Box(card(19, y, 375, 77, radius = 12))
        Box(area(29, y + 10, 57, 57).background(Blue.copy(alpha = 0.38f), RoundedCornerShape(13.dp)))
        Art(R.drawable.package_box, 38, y + 24, 39, 28)
        Label(carrier, 103, y + 14, 180, 20)
        Label(summary, 103, y + 45, 190, 12, Blue, FontWeight.Light)
        Box(area(296, y + 24, 91, 32).background(
            if (status == "In Progress" || status == "Waiting") Color(0x545A7FF3) else Color(0x6194F994),
            RoundedCornerShape(13.dp)
        ), contentAlignment = Alignment.Center) {
            Text(status, color = White, fontWeight = FontWeight.Bold, fontSize = (13 * scale).sp)
        }
    }
    Navigation(navigate, notice)
}

@Composable
private fun Frame.Pickup(
    offer: Boolean, navigate: (Screen) -> Unit, api: PackoApi, token: String?,
    submission: SavedPickup?, submitting: Boolean,
    onSubmit: (Boolean, String) -> Unit,
    notice: (String) -> Unit,
) {
    var carriers by remember(token) { mutableStateOf<List<Carrier>>(emptyList()) }
    var carrierId by remember(token, submission?.carrierId, offer) {
        mutableStateOf(submission?.takeIf { it.offer == offer }?.carrierId.orEmpty())
    }
    var loading by remember(token) { mutableStateOf(token != null) }
    var loadError by remember(token) { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }

    LaunchedEffect(token, retry) {
        if (token == null) return@LaunchedEffect
        loading = true
        loadError = false
        try {
            carriers = api.carriers(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = true
            // 401'de "oturum doldu" mesajı zaten gösteriliyor, üstüne yazmıyoruz.
            if (e !is PackoApiException || e.statusCode != 401) {
                notice(errorMessage(e, "Unable to load delivery companies."))
            }
        } finally {
            loading = false
        }
    }
    val carrier = carriers.firstOrNull { it.carrierId == carrierId }?.name.orEmpty()
    var expanded by remember { mutableStateOf(false) }
    Label("Select Delivery Company", 16, 63, 380, 26, center = true)
    Label("We'll match you with a student using the same\ndelivery company.", 40, 170, 332, 15,
        OnPageSoft, FontWeight.Medium, center = true)
    Label("Delivery Company", 56, 356, 300, 20, weight = FontWeight.SemiBold)
    Box(card(56, 390, 304, 68, shadow = true).clickable {
            if (token == null) {
                navigate(Screen.Login)
            } else if (!loading && !submitting && submission == null) {
                if (loadError || carriers.isEmpty()) retry++
                else expanded = true
            }
        }) {
        Row(Modifier.fillMaxSize().padding(horizontal = (13 * scale).dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(when {
                    loading -> "Loading..."
                    loadError -> "Tap to retry"
                    carriers.isEmpty() && token != null -> "No companies - refresh"
                    else -> carrier.ifEmpty { "Select a Company" }
                }, color = if (carrier.isEmpty()) Hint else Blue, fontWeight = FontWeight.SemiBold,
                fontSize = (16 * scale).sp)
            Text("⌄", color = Blue, fontSize = (22 * scale).sp, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(
            expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.width((304 * scale).dp),
            containerColor = Surface,
            shape = RoundedCornerShape(13.dp),
        ) {
            carriers.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name) },
                    onClick = {
                        carrierId = item.carrierId
                        expanded = false
                    }
                )
            }
        }
    }
    Action(if (submitting) "Submitting..." else "Continue", 610) {
        if (token == null) {
            navigate(Screen.Login)
        } else if (carrierId.isEmpty()) {
            notice("Select a delivery company.")
        } else if (!submitting) {
            onSubmit(offer, carrierId)
        }
    }
    if (offer) Art(R.drawable.offer_mascot, 206, 701, 224, 197, mirror = true)
    else Art(R.drawable.request_mascot, 206, 701, 224, 197, mirror = true)
    Navigation(navigate, notice, active = 1)
}

@Composable
private fun Frame.Waiting(
    message: String,
    navigate: (Screen) -> Unit,
    retry: () -> Unit,
    notice: (String) -> Unit
) {
    Label("Finding a match", 16, 98, 380, 26, center = true)
    Art(R.drawable.match_mascots, -28, 197, 453, 293)
    Label(message, 40, 520, 332, 20, center = true)
    Action("Check now", 710, action = retry)
    Navigation(navigate, notice, active = 1)
}

@Composable
private fun Frame.Match(
    navigate: (Screen) -> Unit,
    match: PickupMatch?,
    next: () -> Unit,
    cancel: () -> Unit,
    notice: (String) -> Unit
) {
    Label("It’s a Match!", 20, 65, 373, 26, center = true)
    Label(when (match?.viewerRole) {
        "REQUESTER" -> "Share your parcel information with your match."
        "HELPER" -> "Your match will share the parcel details with you."
        else -> "Match unavailable"
    }, 20, 128, 372, 15, OnPageSoft, FontWeight.Medium, center = true)
    Art(R.drawable.match_mascots, -28, 197, 453, 293)
    Label("You Matched With", 40, 543, 332, 24, OnPage, FontWeight.Medium, center = true)
    // API henüz eşleşilen kişinin adını göndermiyor.
    Label("A Student", 40, 574, 332, 48, Green, center = true)
    Action("Continue", 710) {
        if (match?.status == "MATCHED") next()
        else notice("This match is not active.")
    }
    Link("Cancel this match.", 779, Pink, cancel)
    Navigation(navigate, notice, active = 1)
}

@Composable
private fun Frame.Details(
    editing: Boolean,
    navigate: (Screen) -> Unit,
    api: PackoApi,
    token: String?,
    match: PickupMatch?,
    cancel: () -> Unit,
    notice: (String) -> Unit
) {
    val matchId = match?.matchId
    val scope = rememberCoroutineScope()

    var details by remember(token, matchId) {
        mutableStateOf<PickupDetails?>(null)
    }
    var pickupCode by remember(token, matchId) { mutableStateOf("") }
    var trackingCode by remember(token, matchId) { mutableStateOf("") }
    var notes by remember(token, matchId) { mutableStateOf("") }
    var loading by remember(token, matchId) { mutableStateOf(true) }
    var saving by remember(token, matchId) { mutableStateOf(false) }
    var loadFailed by remember(token, matchId) { mutableStateOf(false) }
    var retry by remember(token, matchId) { mutableStateOf(0) }

    val allowed = match?.status == "MATCHED" &&
        match.viewerRole == (if (editing) "REQUESTER" else "HELPER")

    LaunchedEffect(token, matchId, retry, allowed) {
        if (token == null || matchId == null || !allowed) {
            loading = false
        } else {
            loading = true
            loadFailed = false
            details = null
            try {
                val result = api.getPickupDetails(token, matchId)
                details = result
                if (editing) {
                    trackingCode = result?.trackingCode.orEmpty()
                    pickupCode = result?.pickupCode.orEmpty()
                    notes = result?.notes.orEmpty()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loadFailed = true
                // 401'de "oturum doldu" mesajı zaten gösteriliyor, üstüne yazmıyoruz.
                if (e !is PackoApiException || e.statusCode != 401) {
                    notice(errorMessage(e, "Unable to load details."))
                }
            } finally {
                loading = false
            }
        }
    }

    if (editing) {
        Label("Enter Details", 35, 95, 342, 26, center = true)
        Label(
            when {
                !allowed || token == null -> "Match unavailable"
                loading -> "Loading details..."
                loadFailed -> "Unable to load details"
                else -> "Share your parcel information with your match."
            },
            20, 158, 372, 15, if (darkMode) OnPage else Navy, FontWeight.Medium, center = true
        )

        Label("Pick up Code", 53, 260, 300, 20, weight = FontWeight.SemiBold)
        Field("Pick up Code", 289, pickupCode, x = 53, width = 304, height = 68,
            hint = "Enter Pick up Code", hintColor = Hint, hintWeight = FontWeight.SemiBold, shadow = true) {
            if (!loading && !saving && !loadFailed && allowed)
                pickupCode = it.take(128)
        }
        Label("Tracking Number", 55, 373, 300, 20, weight = FontWeight.SemiBold)
        Field("Tracking Number", 407, trackingCode, x = 55, width = 304, height = 68,
            hint = "Enter Tracking Number", hintColor = Hint, hintWeight = FontWeight.SemiBold, shadow = true) {
            if (!loading && !saving && !loadFailed && allowed)
                trackingCode = it.take(128)
        }
        Label("Notes (Optional)", 56, 494, 300, 20, weight = FontWeight.SemiBold)
        Field("Notes (Optional)", 523, notes, x = 56, width = 304, height = 68,
            hint = "Anything your match should know?", hintColor = Hint, hintWeight = FontWeight.SemiBold,
            shadow = true) {
            if (!loading && !saving && !loadFailed && allowed)
                notes = it.take(500)
        }
        LockIcon(58, 606, if (darkMode) OnPageSoft else Color(0x80021C6D))
        Label("Your parcel details will only be shared\nwith your match.", 82, 602, 300, 14,
            if (darkMode) OnPageSoft else Color(0x80021C6D), FontWeight.Medium)

        Action(
            when {
                saving -> "Sending..."
                loading -> "Loading..."
                loadFailed -> "Retry"
                else -> "Send Details"
            }, 716
        ) {
            when {
                !allowed || token == null || matchId == null ->
                    notice("Match information unavailable.")
                loading || saving -> Unit
                loadFailed -> retry++
                trackingCode.isBlank() || pickupCode.isBlank() ->
                    notice("Enter both pickup and tracking codes.")
                else -> {
                    saving = true
                    val submitted = PickupDetails(
                        trackingCode.trim(),
                        pickupCode.trim(),
                        notes.trim().ifEmpty { null }
                    )
                    scope.launch {
                        try {
                            details = api.savePickupDetails(
                                token, matchId, submitted
                            )
                            navigate(Screen.WaitPickup)
                            notice("Pickup details sent successfully.")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (e !is PackoApiException || e.statusCode != 401) {
                                notice(errorMessage(e, "Unable to save details. Please try again."))
                            }
                        } finally {
                            saving = false
                        }
                    }
                }
            }
        }
        Link("Cancel this match", 783, Pink, cancel)
    } else if (allowed && token != null && !loading && !loadFailed && details == null) {
        // Figma: "Waiting for Package Details". Bilgiler gelince ekran kendiliğinden değişir.
        LaunchedEffect(token, matchId) {
            while (details == null) {
                kotlinx.coroutines.delay(3000)
                try {
                    details = api.getPickupDetails(token, matchId!!)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Sonraki turda yeniden denenir.
                }
            }
        }
        Label("Waiting for Package Details", 8, 98, 396, 26, center = true)
        Label("Your match is getting the package information ready.\nCheck again in a moment.",
            20, 181, 372, 15, OnPage, FontWeight.Normal, center = true)
        Box(card(48, 249, 316, 140))
        CheckBoxIcon(70, 291, checked = true)
        Box(area(79, 311, 1, 23).background(Hint))
        CheckBoxIcon(70, 335, checked = false)
        Label("You’ve been matched!", 100, 288, 260, 19, Color.Black, FontWeight.ExtraLight)
        Label("Waiting for their details.", 100, 332, 260, 19, Color.Black, FontWeight.ExtraLight)
        Link("Check again", 420) { retry++ }
        Link("Cancel this match.", 446, Coral, cancel)
        val heart = area(178, 649, 284, 240).graphicsLayer(scaleX = -1f, rotationZ = 6.4f)
        Image(painterResource(R.drawable.waiting_mascot), null, heart, contentScale = ContentScale.FillBounds)
    } else {
        Label("Package Details", 50, 94, 313, 26, center = true)
        Label(
            when {
                !allowed || token == null -> "Match unavailable"
                loading -> "Loading package details..."
                loadFailed -> "Unable to load details"
                details == null -> "Waiting for the requester to share details"
                else -> "Your match shared these details"
            },
            20, 152, 372, 15, OnPage, FontWeight.Normal, center = true
        )

        Column(
            card(48, 232, 316, 390)
                .verticalScroll(rememberScrollState())
                .padding((31 * scale).dp),
            verticalArrangement = Arrangement.spacedBy((55 * scale).dp)
        ) {
            listOf(
                "Pick Up Code" to details?.pickupCode,
                "Tracking Code" to details?.trackingCode,
                "Notes" to details?.notes
            ).forEach { (title, value) ->
                Column {
                    Text(
                        title,
                        color = Blue,
                        fontWeight = FontWeight.Black,
                        fontSize = (20 * scale).sp
                    )
                    Spacer(Modifier.height((9 * scale).dp))
                    Text(
                        value ?: if (details != null) "No notes" else "Not available yet",
                        color = Color.Black,
                        fontWeight = FontWeight.Light,
                        fontSize = (19 * scale).sp
                    )
                }
            }
        }

        Action(
            if (loading) "Loading..."
            else if (details == null) "Check Again"
            else "Got It",
            668, x = 47, width = 319, size = 18
        ) {
            if (!loading) {
                if (details == null) retry++
                else navigate(Screen.TakePhoto)
            }
        }

        if (details != null) {
            Link("Refresh details", 772) { retry++ }
        }
        Link("Cancel this match.", 737, Coral, cancel)
    }

    Navigation(navigate, notice, active = 1)
}


@Preview(widthDp = 412, heightDp = 917, showBackground = true)
@Composable
private fun WelcomePreview() = PackoApp()

@Preview(widthDp = 412, heightDp = 917, showBackground = true)
@Composable
private fun MenuPreview() = PackoApp(Screen.Menu)

@Preview(widthDp = 412, heightDp = 917, showBackground = true)
@Composable
private fun CarrierSelectionPreview() = PackoApp(Screen.Request)
