package com.yajana.odu.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class UpdateDownloadException(val reason: Reason) : Exception() {
    enum class Reason {
        Network,
        NotApk,
        TooLarge,
    }
}

class UpdateInstaller(private val context: Context) {
    fun allowed(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun settingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )
    }

    suspend fun download(url: String, apkName: String, onProgress: (Float?) -> Unit): File {
        return withContext(Dispatchers.IO) {
            if (URI(url).scheme != "https") throw UpdateDownloadException(UpdateDownloadException.Reason.Network)
            val directory = File(context.cacheDir, "updates").apply { mkdirs() }
            directory.listFiles()?.forEach { file -> file.delete() }
            val dest = File(directory, safeName(apkName))
            var connection: HttpURLConnection? = null
            try {
                var current = url
                for (hop in 0 until 5) {
                    connection?.disconnect()
                    connection = open(current)
                    val code = connection.responseCode
                    if (code in 300..399) {
                        current = redirectTarget(current, connection)
                        continue
                    }
                    if (code !in 200..299) throw UpdateDownloadException(UpdateDownloadException.Reason.Network)
                    copy(connection, dest, onProgress)
                    if (!looksLikeZip(dest)) {
                        dest.delete()
                        throw UpdateDownloadException(UpdateDownloadException.Reason.NotApk)
                    }
                    return@withContext dest
                }
                throw UpdateDownloadException(UpdateDownloadException.Reason.Network)
            } catch (error: UpdateDownloadException) {
                dest.delete()
                throw error
            } catch (_: IOException) {
                dest.delete()
                throw UpdateDownloadException(UpdateDownloadException.Reason.Network)
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            clipData = ClipData.newRawUri("odu-update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun open(url: String): HttpURLConnection {
        return (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Accept", "$APK_MIME,*/*")
            setRequestProperty("User-Agent", "Odu")
        }
    }

    private fun redirectTarget(current: String, connection: HttpURLConnection): String {
        val location = connection.getHeaderField("Location")
            ?: throw UpdateDownloadException(UpdateDownloadException.Reason.Network)
        val resolved = URI(current).resolve(location)
        if (resolved.scheme != "https") throw UpdateDownloadException(UpdateDownloadException.Reason.Network)
        return resolved.toString()
    }

    private suspend fun copy(connection: HttpURLConnection, dest: File, onProgress: (Float?) -> Unit) {
        val total = connection.contentLengthLong
        if (total > MAX_BYTES) throw UpdateDownloadException(UpdateDownloadException.Reason.TooLarge)
        connection.inputStream.use { input ->
            dest.outputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var readTotal = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    readTotal += read
                    if (readTotal > MAX_BYTES) throw UpdateDownloadException(UpdateDownloadException.Reason.TooLarge)
                    output.write(buffer, 0, read)
                    if (total > 0L) onProgress(readTotal.toFloat() / total.toFloat())
                }
            }
        }
    }

    private fun looksLikeZip(file: File): Boolean {
        if (file.length() < 4L) return false
        val header = ByteArray(2)
        file.inputStream().use { input ->
            if (input.read(header) < 2) return false
        }
        return header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
    }

    private fun safeName(name: String): String {
        val cleaned = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "odu-update.apk" }
        return if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "$cleaned.apk"
    }

    companion object {
        private const val APK_MIME = "application/vnd.android.package-archive"
        private const val MAX_BYTES = 200L * 1024L * 1024L
    }
}
