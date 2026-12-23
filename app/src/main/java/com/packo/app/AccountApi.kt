package com.packo.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* ÜYE 1 ve sahipsiz kısımlar: hesap, güven durumu ve başvuru uçları. */

internal data class Profile(
    val studentNumber: String, val email: String, val firstName: String, val lastName: String,
    val phone: String?, val dorm: String?, val notifications: Boolean,
)
internal data class Sanction(val id: String, val rule: String, val action: String, val createdAt: String, val endsAt: String?)
internal data class Standing(
    val state: String, val credits: Int, val maxCredits: Int, val delivered: Int,
    val requested: Int, val warnings: Int, val sanctions: List<Sanction>,
) {
    /** Şu an geçerli olan en yeni ceza; yoksa en yeni kayıt. */
    val current: Sanction? get() = sanctions.firstOrNull { it.action != "WARNING" } ?: sanctions.firstOrNull()
}
internal data class ActiveEntry(val kind: String, val status: String, val carrier: String, val createdAt: String)
internal data class HistoryItem(
    val matchId: String, val carrier: String, val status: String, val role: String,
    val partner: String, val email: String?, val updatedAt: String,
)
internal data class Case(
    val id: String, val type: String, val status: String, val category: String?, val description: String,
    val matchId: String?, val reply: String?, val replyDue: String?, val createdAt: String, val openedByMe: Boolean,
)

private fun JSONObject.text(name: String): String? = if (isNull(name)) null else getString(name)
private fun <T> JSONArray.map(item: (JSONObject) -> T): List<T> = List(length()) { item(getJSONObject(it)) }

private fun profile(o: JSONObject) = Profile(
    o.getString("studentNumber"), o.getString("email"), o.getString("firstName"), o.getString("lastName"),
    o.text("phone"), o.text("dorm"), o.optBoolean("notificationsEnabled", true),
)

private fun case(o: JSONObject) = Case(
    o.getString("id"), o.getString("type"), o.getString("status"), o.text("category"), o.getString("description"),
    o.text("matchId"), o.text("reply"), o.text("replyDue"), o.getString("createdAt"), o.getBoolean("openedByMe"),
)

internal fun parseStanding(o: JSONObject) = Standing(
    o.getString("state"), o.getInt("credits"), o.getInt("maxCredits"), o.getInt("delivered"),
    o.getInt("requested"), o.getInt("warnings"),
    o.getJSONArray("sanctions").map {
        Sanction(it.getString("id"), it.getString("rule"), it.getString("action"), it.getString("createdAt"), it.text("endsAt"))
    },
)

/**
 * Oturumdaki öğrencinin sunucu verileri. Ekranlar LocalAccount üzerinden okur;
 * null ise (önizleme) tasarımdaki örnek değerler gösterilir.
 */
internal class AccountState(
    private val api: PackoApi,
    private val token: String,
    private val scope: CoroutineScope,
    val notice: (String) -> Unit,
) {
    var profile by mutableStateOf<Profile?>(null)
        private set
    var standing by mutableStateOf<Standing?>(null)
        private set
    var entries by mutableStateOf<List<ActiveEntry>>(emptyList())
        private set
    var history by mutableStateOf<List<HistoryItem>>(emptyList())
        private set
    var cases by mutableStateOf<List<Case>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set

    private suspend fun get(path: String) = api.send("GET", path, token)

    suspend fun load(screen: Screen) {
        try {
            if (profile == null) profile = profile(JSONObject(get("/v1/me")))
            standing = parseStanding(JSONObject(get("/v1/me/standing")))
            when (screen) {
                Screen.Menu -> {
                    entries = JSONArray(get("/v1/me/entries")).map {
                        ActiveEntry(it.getString("kind"), it.getString("status"), it.getString("carrierName"), it.getString("createdAt"))
                    }
                    loadHistory()
                }
                Screen.ParcelHistory, Screen.Report -> loadHistory()
                Screen.Help, Screen.ReportStatus, Screen.TellSide -> {
                    loadHistory()
                    cases = JSONArray(get("/v1/cases")).map(::case)
                }
                else -> Unit
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is PackoApiException || e.statusCode != 401) {
                notice(errorMessage(e, "Unable to load your account."))
            }
        }
    }

    private suspend fun loadHistory() {
        history = JSONArray(get("/v1/me/history")).map {
            HistoryItem(
                it.getString("matchId"), it.getString("carrier"), it.getString("status"), it.getString("role"),
                it.getString("partnerName"), it.text("partnerEmail"), it.getString("updatedAt"),
            )
        }
    }

    fun update(change: JSONObject) = run("Unable to save.") {
        profile = profile(JSONObject(api.send("PUT", "/v1/me", token, change)))
    }

    /** Form gönderir; başarılı olursa [done] çalışır. */
    fun send(path: String, body: JSONObject, done: () -> Unit) = run("Sending failed. Please try again.") {
        api.send("POST", path, token, body)
        done()
    }

    private fun run(fallback: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e !is PackoApiException || e.statusCode != 401) notice(errorMessage(e, fallback))
            } finally {
                busy = false
            }
        }
    }
}

internal val LocalAccount = staticCompositionLocalOf<AccountState?> { null }

/** Sunucunun UTC zamanını telefonun saatine çevirir (minSdk 24 olduğu için java.time yok). */
internal fun formatTime(iso: String?, pattern: String = "d MMM yyyy, HH:mm"): String = try {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    parser.timeZone = TimeZone.getTimeZone("UTC")
    SimpleDateFormat(pattern, Locale.US).format(parser.parse(iso!!.take(19))!!)
} catch (e: Exception) {
    "-"
}

internal fun millisUntil(iso: String?): Long = try {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
    parser.timeZone = TimeZone.getTimeZone("UTC")
    (parser.parse(iso!!.take(19))!!.time - Date().time).coerceAtLeast(0)
} catch (e: Exception) {
    0
}

internal fun ruleName(rule: String) = when (rule) {
    "NO_SHOW" -> "Missed meeting"
    "COLLECTOR_CANCEL" -> "Cancelled pick-ups"
    "LATE_DELIVERY" -> "Late delivery"
    "FALSE_INFO" -> "False pick-up info"
    "DAMAGE" -> "Damaged package"
    "LOSS_THEFT" -> "Lost or stolen package"
    "HARASSMENT" -> "Harassment"
    else -> rule
}

internal fun actionName(sanction: Sanction) = when (sanction.action) {
    "WARNING" -> "Warning"
    "PAUSE" -> "Collecting pause"
    "BAN" -> "Permanent ban"
    "FREEZE" -> "Account frozen"
    else -> "Suspension"
}
