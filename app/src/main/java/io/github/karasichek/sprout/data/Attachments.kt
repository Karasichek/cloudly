package io.github.karasichek.sprout.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream

/** Turns picked files into prompt parts: images are scaled down and sent as data: URLs. */
object Attachments {
    private const val MAX_EDGE = 2048
    private const val RECOMPRESS_ABOVE = 1_500_000

    fun describe(ctx: Context, uri: Uri): Attachment {
        var name = uri.lastPathSegment ?: "file"
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { name = it }
        }
        val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
        return Attachment(uri, mime, name)
    }

    const val NO_IMAGES = "The selected model can't see images. Pick a vision model to send a photo."

    /** Whether the model takes pictures; one whose capabilities the server didn't send is given the benefit. */
    fun takesImages(imageInput: Boolean?) = imageInput != false

    /**
     * A prompt part for an attachment. Models only take what they can (images, sometimes PDF);
     * the rest (audio, video, archives, any files) goes onto the environment's disk and the agent is told where.
     */
    /** [uploads] is where a file that can't go into the message is saved: the chat's own folder for a regular chat. */
    fun toParts(ctx: Context, a: Attachment, uploads: String = UPLOADS): List<JsonObject> {
        val m = io.github.karasichek.sprout.Graph.catalog.model(io.github.karasichek.sprout.Graph.prefs.providerId, io.github.karasichek.sprout.Graph.prefs.modelId)
        val images = takesImages(m?.capabilities?.input?.image)
        // an image for a model that can't see it: on this phone it still goes to disk for the agent, but on
        // someone else's computer there is nowhere to put it, so say plainly what is wrong
        if (a.isImage && !images && io.github.karasichek.sprout.Graph.devices.isRemote) throw java.io.IOException(NO_IMAGES)
        val inline = (a.isImage && images) || (a.mime == "application/pdf" && m?.capabilities?.input?.pdf == true)
        if (inline) {
            val (bytes, mime, name) = prepared(ctx, a)
            val part = buildJsonObject {
                put("type", "file")
                put("mime", mime)
                put("filename", name)
                put("url", "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP))
            }
            saveUpload(name, bytes)
            return listOf(part)
        }
        if (io.github.karasichek.sprout.Graph.devices.isRemote) {
            // a file can't be put on someone else's computer: send the text right in the message
            if (!isTextLike(a.mime, a.name)) throw java.io.IOException("Only images and text files can be sent to a remote device")
            val bytes = ctx.contentResolver.openInputStream(a.uri)!!.use { readAtMost(it, 256_000) }
                ?: throw java.io.IOException("Only images and text files can be sent to a remote device")
            return listOf(synthetic("<attached-file name=\"${a.name}\" mime=\"${a.mime}\" size=\"${bytes.size}\"/>\nContents of ${a.name}:\n```\n${String(bytes)}\n```"))
        }
        val saved = ctx.contentResolver.openInputStream(a.uri)!!.use { s -> saveUpload(a.name, uploads) { o -> s.copyTo(o) } } ?: return emptyList()
        return listOf(uploaded(saved.first, a.name, a.mime, saved.second))
    }

    private fun uploaded(guest: String, name: String, mime: String, size: Long) = synthetic(
        "<attached-file path=\"$guest\" name=\"$name\" mime=\"$mime\" size=\"$size\"/>\n" +
            "The user attached the file $name ($mime, ${human(size)}). It is saved at $guest — open it with your tools when needed.",
    )

    private fun saveUpload(name: String, bytes: ByteArray, uploads: String = UPLOADS): String? =
        saveUpload(name, uploads) { it.write(bytes) }?.first

    private fun saveUpload(name: String, uploads: String = UPLOADS, write: (java.io.OutputStream) -> Unit): Pair<String, Long>? {
        if (io.github.karasichek.sprout.Graph.devices.isRemote) return null
        val dir = io.github.karasichek.sprout.Graph.paths.host(uploads).apply { mkdirs() }
        var f = java.io.File(dir, safeName(name))
        var i = 2
        while (f.exists()) { f = java.io.File(dir, safeName(name).let { n -> n.substringBeforeLast('.', n) + "-$i" + (if ('.' in n) "." + n.substringAfterLast('.') else "") }); i++ }
        f.outputStream().use(write)
        return "$uploads/${f.name}" to f.length()
    }

    private const val MAX_INLINE = 32_000_000

    /** Reads the whole stream, or null if it holds more than [max] bytes. */
    private fun readAtMost(inp: java.io.InputStream, max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = inp.read(buf); if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(buf, 0, n)
        }
    }

    private fun prepared(ctx: Context, a: Attachment): Triple<ByteArray, String, String> {
        var bytes = ctx.contentResolver.openInputStream(a.uri)!!.use { readAtMost(it, MAX_INLINE) }
            ?: throw java.io.IOException("File is too large to attach")
        var mime = a.mime
        var name = a.name
        if (a.isImage && mime != "image/gif" && (bytes.size > RECOMPRESS_ABOVE || largeEdge(bytes) > MAX_EDGE)) {
            bytes = recompress(bytes)
            mime = "image/jpeg"
            name = name.substringBeforeLast('.') + ".jpg"
        }
        return Triple(bytes, mime, name)
    }

    const val UPLOADS = "/root/uploads"

    /**
     * A file link only this phone can open (content://) must never reach the server: it takes the link in, keeps it in
     * the chat, and from then on refuses every message there (#54). Such a file goes as a note with its name.
     */
    fun sendable(p: JsonObject): JsonObject {
        fun s(k: String) = (p[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
        if (s("type") != "file") return p
        val url = s("url").orEmpty()
        if (listOf("data:", "http://", "https://", "file://").any { url.startsWith(it, ignoreCase = true) }) return p
        return synthetic("[The file ${s("filename") ?: "file"} could not be sent with this message.]") // i18n-ignore
    }

    fun synthetic(text: String) = buildJsonObject { put("type", "text"); put("text", text); put("synthetic", true) }

    private fun safeName(n: String) = n.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "file" }

    fun isTextLike(mime: String, name: String) = mime.startsWith("text/") || mime in setOf("application/json", "application/xml", "application/javascript", "application/x-sh", "application/yaml", "application/toml") ||
        name.substringAfterLast('.', "").lowercase() in setOf("txt", "md", "json", "kt", "java", "py", "js", "ts", "tsx", "c", "h", "cpp", "rs", "go", "sh", "yml", "yaml", "toml", "xml", "html", "css", "csv", "log", "ini", "conf", "gradle", "kts", "sql")

    fun human(b: Long) = when { b >= 1_000_000 -> "%.1f MB".format(b / 1e6); b >= 1000 -> "%.0f KB".format(b / 1e3); else -> "$b B" }

    /** Synthetic part with an attachment → (name, path); null if it isn't an attachment. */
    fun parseAttached(text: String): Pair<String, String?>? {
        if (!text.startsWith("<attached-file ")) return null
        val head = text.substringBefore("/>")
        fun attr(k: String) = Regex("$k=\"([^\"]*)\"").find(head)?.groupValues?.get(1)
        return (attr("name") ?: "file") to attr("path")
    }

    private fun largeEdge(b: ByteArray): Int {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)
        return maxOf(o.outWidth, o.outHeight)
    }

    private fun recompress(b: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_EDGE * 2) sample *= 2
        var bmp = BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return b
        val scale = MAX_EDGE.toFloat() / maxOf(bmp.width, bmp.height)
        val m = Matrix()
        if (scale < 1f) m.postScale(scale, scale)
        val rotation = runCatching {
            when (ExifInterface(b.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (rotation != 0f) m.postRotate(rotation)
        if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
        return out.toByteArray()
    }
}
