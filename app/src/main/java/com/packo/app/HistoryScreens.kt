package com.packo.app

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/*
 * Kargo geçmişi (Figma: "parcel history" ve "Parcel Information").
 * Kayıtlar sunucudan gelir; önizlemede tasarımdaki örnekler görünür. Fotoğraf henüz yok.
 */

private data class Parcel(
    val name: String, val carrier: String, val status: String,
    val place: String, val time: String, val mail: String,
)

private val Parcels = listOf(
    Parcel("Clara Scott", "MNG kargo", "Delivered", "Güney Kız Yurdu", "20.00 / 28.10.2026",
        "clara.scott@std.yeditepe.edu.tr"),
    Parcel("Elif Demir", "Trendyol Express", "Collected", "Kuzey Kız Yurdu", "18.30 / 05.12.2026",
        "elif.shshsh@std.yeditepe.edu.tr"),
)

@Composable
internal fun Frame.ParcelHistory(back: () -> Unit, navigate: (Screen) -> Unit, notice: (String) -> Unit) {
    var selected by remember { mutableStateOf<Parcel?>(null) }
    var photo by remember { mutableStateOf(false) }

    Label("Parcel History", 16, 97, 380, 32, center = true)
    val account = LocalAccount.current
    val parcels = account?.history?.map {
        Parcel(it.partner, it.carrier, it.status.lowercase().replaceFirstChar(Char::uppercase), "-",
            formatTime(it.updatedAt), it.email ?: "-")
    } ?: Parcels
    if (parcels.isEmpty()) Label("No parcels yet.", 16, 280, 380, 16, Blue, FontWeight.Light, center = true)
    LazyColumn(area(0, 250, 412, 455)) {
        itemsIndexed(parcels) { index, parcel ->
            val x = 41 - (index % 5) * 2
            Box(Modifier.fillMaxWidth().height((91 * verticalScale).dp)) {
                Box(card(x, 8, 310, 66).clickable(role = Role.Button) { selected = parcel })
                Txt(parcel.name, x + 33, 23, 150, color = Blue, weight = FontWeight.SemiBold)
                Txt(parcel.carrier, x + 33, 41, 150, color = Color(0xFFFFA8A8))
                Box(area(231, 23, 91, 32).background(Color(0xFFC4FAC4), RoundedCornerShape((13 * scale).dp)),
                    contentAlignment = Alignment.Center) {
                    Text(parcel.status, color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = (13 * scale).sp, letterSpacing = 0.sp)
                }
            }
        }
    }
    TextAction("Go Back.", 716, size = 18, action = back)
    Navigation(navigate, notice, active = 3)

    selected?.let { parcel ->
        ParcelInformation(parcel, { selected = null }) {
            // Gerçek fotoğraflar yükleme eklenince gelecek; önizlemede örnek görsel var.
            if (account == null) photo = true else notice("The parcel photo is not available yet.")
        }
    }
    if (photo) ParcelPhoto({ photo = false }, notice)
}

@Composable
private fun ParcelInformation(parcel: Parcel, close: () -> Unit, showPhoto: () -> Unit) {
    Dialog(onDismissRequest = close) {
        val shape = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxWidth().background(Surface, shape).border(0.5.dp, Blue, shape)) {
            Image(painterResource(R.drawable.parcel_avatar), null,
                Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 16.dp).size(78.dp, 68.dp))
            Column(Modifier.padding(horizontal = 22.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Parcel Information", color = Blue, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                listOf(
                    "Carrier" to parcel.carrier, "Meeting Place" to parcel.place,
                    "Meeting Date" to parcel.time, "Contact" to parcel.mail,
                ).forEach { (label, value) ->
                    Row {
                        Text("$label : ", color = Blue, fontSize = 14.sp)
                        Text(value, color = Blue, fontSize = 14.sp, fontWeight = FontWeight.Light)
                    }
                }
                val button = RoundedCornerShape(6.dp)
                Text("Parcel photo", Modifier.border(0.5.dp, Blue, button)
                    .clickable(role = Role.Button, onClick = showPhoto).padding(horizontal = 10.dp, vertical = 7.dp),
                    color = Blue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Kargo fotoğrafı; sağ alttaki ikonla kullanıcının seçtiği yere kaydedilir. */
@Composable
private fun ParcelPhoto(close: () -> Unit, notice: (String) -> Unit) {
    val context = LocalContext.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            val saved = runCatching {
                val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.package_box)
                context.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }.getOrDefault(false)
            notice(if (saved) "Photo saved." else "The photo could not be saved.")
        }
    }
    Dialog(onDismissRequest = close) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.75f).background(Surface, RoundedCornerShape(16.dp))) {
            Image(painterResource(R.drawable.package_box), "Parcel photo",
                Modifier.fillMaxWidth().padding(32.dp).align(Alignment.Center), contentScale = ContentScale.FillWidth)
            Box(Modifier.align(Alignment.BottomEnd).padding(12.dp).size(48.dp).background(Blue, CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Download photo") { save.launch("packo-parcel.png") },
                contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_download), "Download photo", Modifier.size(26.dp))
            }
        }
    }
}
