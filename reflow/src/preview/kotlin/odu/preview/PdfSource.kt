package odu.preview

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

internal data class ResolvedPdf(
    val file: Path,
    val label: String,
    val temporary: Boolean,
)

internal fun resolvePdf(source: String): ResolvedPdf {
    val trimmed = source.trim()
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        val downloaded = Files.createTempFile("odu-preview-", ".pdf")
        download(trimmed, downloaded)
        return ResolvedPdf(downloaded, trimmed, temporary = true)
    }
    val path = Path.of(trimmed).toAbsolutePath().normalize()
    if (!Files.isRegularFile(path)) error("PDF not found: $trimmed")
    return ResolvedPdf(path, path.toString(), temporary = false)
}

private fun download(url: String, destination: Path) {
    val client = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(20))
        .build()
    val request = HttpRequest.newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(45))
        .header("User-Agent", "Odu-reflow-preview")
        .GET()
        .build()
    val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
    if (response.statusCode() !in 200..299) {
        error("Download failed (${response.statusCode()}): $url")
    }
    Files.write(destination, response.body())
}
