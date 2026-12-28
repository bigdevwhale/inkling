package app.inkling.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** The pictures of tasks, materials and notes: the app's own files, so they stay when the gallery's are deleted and go into the backup. */
object Photos {
    private const val SIDE = 2560   // small handwriting stays readable, and a photo takes about a megabyte

    private fun dir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }
    /** The address the FileProvider gives to a file of ours (see shared_files.xml). */
    private fun home(ctx: Context) = "content://${ctx.packageName}.files/photos/"
    private fun uri(ctx: Context, f: File): Uri = Uri.parse(home(ctx) + f.name)
    private fun own(ctx: Context, uri: String): File? = if (uri.startsWith(home(ctx))) File(dir(ctx), uri.substringAfterLast('/')) else null

    /** An empty file for the camera to write into. */
    fun blank(ctx: Context): Uri = uri(ctx, File(dir(ctx), "board_${UUID.randomUUID()}.jpg"))

    /** Copies a picture of the gallery into the app, the right way up; null when it can't be read. */
    suspend fun keep(ctx: Context, from: Uri): String? = withContext(Dispatchers.IO) {
        val f = File(dir(ctx), "pic_${UUID.randomUUID()}.jpg")
        runCatching {
            val b = decode(ctx, from, SIDE)
            f.outputStream().use { check(b.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            uri(ctx, f).toString()
        }.onFailure { f.delete(); Log.w("Photos", "not kept", it) }.getOrNull()
    }

    /** A picture no longer than about [side], for the screen. */
    suspend fun small(ctx: Context, uri: String, side: Int): Bitmap? = withContext(Dispatchers.IO) { runCatching { decode(ctx, Uri.parse(uri), side) }.getOrNull() }

    private fun decode(ctx: Context, uri: Uri, side: Int): Bitmap = ImageDecoder.decodeBitmap(own(ctx, uri.toString())?.let { ImageDecoder.createSource(it) } ?: ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val long = maxOf(info.size.width, info.size.height)
        if (long > side) d.setTargetSize((info.size.width.toLong() * side / long).toInt().coerceAtLeast(1), (info.size.height.toLong() * side / long).toInt().coerceAtLeast(1))
    }

    /** Deletes the app's own copies nobody shows any more. */
    fun drop(ctx: Context, uris: Collection<String>) = uris.forEach { own(ctx, it)?.delete() }
}
