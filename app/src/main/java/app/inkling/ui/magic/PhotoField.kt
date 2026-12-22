package app.inkling.ui.magic

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.inkling.data.Photos
import app.inkling.domain.tr
import app.inkling.ui.components.Icon
import app.inkling.ui.components.Icons
import app.inkling.ui.theme.C
import app.inkling.ui.theme.T
import kotlinx.coroutines.launch

/** The pictures of a form being filled in; [busy] while those from the gallery are copied. */
class PhotoState(start: List<String>) {
    var list by mutableStateOf(start)
    var busy by mutableStateOf(false)
    val text get() = list.joinToString("\n")
}

private fun open(ctx: Context, uri: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(uri), "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
}

@Composable
private fun picture(uri: String, side: Int): Bitmap? {
    val ctx = LocalContext.current
    val b by produceState<Bitmap?>(null, uri) { value = Photos.small(ctx, uri, side) }
    return b
}

/** Pictures for a task or a material: from the phone's own camera or several at once from the gallery; a cross takes one away. */
@Composable
fun PhotoField(p: PhotoState, camera: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Uri?>(null) }
    val shoot = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) pending?.let { p.list = p.list + it.toString() } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            p.busy = true
            scope.launch {
                var lost = 0
                uris.forEach { u -> val k = Photos.keep(ctx, u); if (k != null) p.list = p.list + k else lost++ }
                p.busy = false
                if (lost > 0) Toast.makeText(ctx, tr("Не удалось открыть фото: $lost", "Couldn't open photos: $lost"), Toast.LENGTH_LONG).show()
            }
        }
    }
    Column(modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(Icons.CAMERA, camera) { pending = Photos.blank(ctx); runCatching { shoot.launch(pending!!) } }
            Pill(Icons.GALLERY, if (p.busy) tr("Копируем…", "Copying…") else tr("Из галереи", "From the gallery")) {
                if (!p.busy) runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
        }
        if (p.list.isNotEmpty()) Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            p.list.forEach { u ->
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).background(C.card2).clickable { open(ctx, u) }) {
                    picture(u, 320)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    val away = tr("Убрать фото", "Remove the photo")
                    Box(Modifier.align(Alignment.TopEnd).size(36.dp).clip(CircleShape).clickable { p.list = p.list - u }.semantics { contentDescription = away }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(C.card), contentAlignment = Alignment.Center) { Icon(Icons.CLOSE, C.ink, 13.dp) } }
                }
            }
        }
    }
}

@Composable
private fun Pill(icon: Icons, label: String, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(C.card2).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, C.ink, 16.dp); Spacer(Modifier.width(6.dp)); Text(label, style = T.smallB) }
}

/** The pictures on the finished page: one across the whole width, several in a row to leaf through. A tap opens the phone's viewer. */
@Composable
fun PhotoStrip(photos: List<String>, modifier: Modifier = Modifier) {
    if (photos.isEmpty()) return
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    if (photos.size == 1) picture(photos[0], 1280)?.let { Image(it.asImageBitmap(), null, modifier.fillMaxWidth().height(220.dp).clip(shape).clickable { open(ctx, photos[0]) }, contentScale = ContentScale.Crop) }
    else Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        photos.forEach { u -> Box(Modifier.width(150.dp).height(200.dp).clip(shape).background(C.card2).clickable { open(ctx, u) }) {
            picture(u, 800)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } } }
    }
}
