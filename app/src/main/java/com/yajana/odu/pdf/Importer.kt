package com.yajana.odu.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.yajana.odu.data.DocumentRecord
import com.yajana.odu.data.Library
import io.legere.pdfiumandroid.PdfiumCore
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ImportException(message: String) : Exception(message)

class Importer(
    private val context: Context,
    private val library: Library,
) {
    suspend fun importIntent(intent: Intent, onProgress: (Float?) -> Unit = {}): String? {
        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> streamUri(intent)
            else -> null
        } ?: return null
        return when (uri.scheme) {
            "http", "https" -> importUrl(uri.toString(), onProgress)
            else -> importUri(uri, onProgress)
        }
    }

    suspend fun importUrl(raw: String, onProgress: (Float?) -> Unit = {}): String = withContext(Dispatchers.IO) {
        val url = raw.trim()
        val parsed = runCatching { URI(url) }.getOrElse {
            throw ImportException("Enter a full PDF link.")
        }
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            throw ImportException("Use an http or https link.")
        }
        if (parsed.host.isNullOrBlank()) throw ImportException("That link is missing a host.")
        val temp = File.createTempFile("download-", ".pdf", context.cacheDir)
        try {
            download(url, temp, onProgress)
            if (!looksLikePdf(temp)) throw ImportException("That link did not return a PDF.")
            store(temp, sourceLabel = url, fallbackTitle = titleFromLabel(url))
        } finally {
            temp.delete()
        }
    }

    suspend fun importUri(uri: Uri, onProgress: (Float?) -> Unit = {}): String = withContext(Dispatchers.IO) {
        val label = displayName(uri) ?: uri.lastPathSegment ?: "PDF"
        val temp = File.createTempFile("import-", ".pdf", context.cacheDir)
        try {
            openStream(uri).use { input -> copyBounded(input, temp, onProgress) }
            if (!looksLikePdf(temp)) throw ImportException("That file is not a PDF.")
            store(temp, sourceLabel = label, fallbackTitle = titleFromLabel(label))
        } finally {
            temp.delete()
        }
    }

    private suspend fun store(source: File, sourceLabel: String, fallbackTitle: String): String {
        val id = sha256(source).take(20)
        val dest = library.pdfFile(id)
        val created = !dest.exists()
        try {
            if (source.absolutePath != dest.absolutePath) {
                source.copyTo(dest, overwrite = true)
            }
            val pageCount = pageCount(dest)
            val title = readTitle(dest) ?: fallbackTitle
            val existing = library.find(id)
            library.upsert(
                (existing ?: DocumentRecord(id = id, title = title, sourceLabel = sourceLabel, openedAt = 0L)).copy(
                    title = title.ifBlank { fallbackTitle },
                    sourceLabel = sourceLabel,
                    openedAt = System.currentTimeMillis(),
                    pageCount = pageCount,
                ),
            )
            return id
        } catch (error: Exception) {
            if (created) dest.delete()
            throw error
        }
    }

    private fun download(url: String, dest: File, onProgress: (Float?) -> Unit) {
        var current = url
        var connection: HttpURLConnection? = null
        try {
            for (hop in 0 until 5) {
                connection?.disconnect()
                connection = open(current)
                val code = connection.responseCode
                if (code in 300..399) {
                    current = redirectTarget(current, connection)
                    continue
                }
                if (code !in 200..299) throw ImportException("Could not download the PDF ($code).")
                copyResponse(connection, dest, onProgress)
                return
            }
            throw ImportException("Could not download the PDF (too many redirects).")
        } finally {
            connection?.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        return (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "Odu/1.0")
            setRequestProperty("Accept", "application/pdf,*/*")
        }
    }

    private fun redirectTarget(current: String, connection: HttpURLConnection): String {
        val location = connection.getHeaderField("Location")
            ?: throw ImportException("Could not download the PDF (${connection.responseCode}).")
        val resolved = URI(current).resolve(location)
        val secure = URI(current).scheme == "https"
        val allowed = resolved.scheme == "https" || (resolved.scheme == "http" && !secure)
        if (!allowed) throw ImportException("Could not download the PDF (${connection.responseCode}).")
        return resolved.toString()
    }

    private fun copyResponse(connection: HttpURLConnection, dest: File, onProgress: (Float?) -> Unit) {
        val total = connection.contentLengthLong
        if (total > MAX_BYTES) throw ImportException("That PDF is larger than 300 MB.")
        connection.inputStream.use { input ->
            dest.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER)
                var readTotal = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    readTotal += read
                    if (readTotal > MAX_BYTES) throw ImportException("That PDF is larger than 300 MB.")
                    output.write(buffer, 0, read)
                    if (total > 0L) onProgress(readTotal.toFloat() / total.toFloat())
                }
            }
        }
    }

    private fun copyBounded(input: InputStream, dest: File, onProgress: (Float?) -> Unit) {
        dest.outputStream().use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER)
            var readTotal = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                readTotal += read
                if (readTotal > MAX_BYTES) throw ImportException("That PDF is larger than 300 MB.")
                output.write(buffer, 0, read)
            }
        }
        onProgress(null)
    }

    private fun openStream(uri: Uri): InputStream {
        return when (uri.scheme) {
            "file" -> {
                val path = uri.path ?: throw ImportException("Could not read that file.")
                val file = File(path)
                if (!file.canRead()) throw ImportException("Could not read that file.")
                file.inputStream()
            }
            else -> context.contentResolver.openInputStream(uri)
                ?: throw ImportException("Could not read that PDF.")
        }
    }

    private fun displayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }

    private fun pageCount(file: File): Int {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            return android.graphics.pdf.PdfRenderer(descriptor).use { it.pageCount }
        } catch (_: Exception) {
            throw ImportException("That PDF could not be opened.")
        } finally {
            runCatching { descriptor.close() }
        }
    }

    private fun readTitle(file: File): String? {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            PdfiumCore(context).newDocument(descriptor).use { document ->
                document.getDocumentMeta().title?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { descriptor.close() }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun looksLikePdf(file: File): Boolean {
        if (file.length() < 5L) return false
        val header = ByteArray(5)
        file.inputStream().use { input ->
            if (input.read(header) < 5) return false
        }
        return header.decodeToString() == "%PDF-"
    }

    private fun titleFromLabel(label: String): String {
        val leaf = label.substringAfterLast('/').substringBefore('?').ifBlank { label }
        val decoded = runCatching { URLDecoder.decode(leaf, Charsets.UTF_8.name()) }.getOrDefault(leaf)
        return decoded.removeSuffix(".pdf").removeSuffix(".PDF").ifBlank { "Untitled" }
    }

    private fun streamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    private companion object {
        const val MAX_BYTES = 300L * 1024L * 1024L
        const val DEFAULT_BUFFER = 16 * 1024
    }
}
