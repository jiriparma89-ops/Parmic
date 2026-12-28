package cz.parma.fit

import java.io.EOFException
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.SSLException

private const val apkLimit = 180L * 1024 * 1024

// Re-open the canonical URL on retry. Never persist a temporary signed redirect.
internal fun updateConnection(url: String, attempt: Int): HttpURLConnection {
    val api = url.startsWith("https://api.github.com/")
    val address = if (api || attempt == 1) url else "$url?retry=${System.currentTimeMillis()}"
    return (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 60_000
        useCaches = false
        instanceFollowRedirects = true
        setRequestProperty("User-Agent","Parmic-Updater")
        setRequestProperty("Cache-Control","no-cache")
        setRequestProperty("Accept-Encoding","identity")
        setRequestProperty("Accept", if (api) "application/vnd.github+json" else "*/*")
    }
}

internal fun checkUpdateStatus(status: Int) {
    if (status == 408 || status in 500..599) throw IOException("HTTP $status")
    check(status == 200 || status == 206) {
        when (status) {
            403, 429 -> "GitHub přístup dočasně omezil (HTTP $status). Zkus to později."
            else -> "Stažení aktualizace selhalo (HTTP $status)."
        }
    }
}

internal fun <T> updateAttempts(pause: (Long) -> Unit = { Thread.sleep(it) }, action: (Int) -> T): T {
    for (attempt in 1..3) {
        try {
            return action(attempt)
        } catch (e: IOException) {
            if (e is SSLException) throw IllegalStateException("Zabezpečené spojení nelze ověřit.", e)
            if (attempt == 3) throw IllegalStateException(
                "Stažení se nepodařilo ani po třech pokusech. Zkontroluj připojení a volné místo.", e)
            pause(750L * attempt)
        }
    }
    error("Stažení nebylo dokončeno.")
}

// A ranged response may only append the exact missing suffix. An ordinary
// response after a Range request must replace the partial file, never append.
internal fun downloadUpdate(
    file: File, expected: String,
    connect: (Int) -> HttpURLConnection,
    progress: (Int, Long, Long?) -> Unit,
    pause: (Long) -> Unit = { Thread.sleep(it) }
) {
    require(file.length() == 0L)
    updateAttempts(pause) { attempt ->
        val offset = file.length()
        progress(attempt, offset, null)
        val conn = connect(attempt)
        try {
            if (offset > 0) conn.setRequestProperty("Range", "bytes=$offset-")
            val status = conn.responseCode
            if (status == 416 && offset > 0) {
                // A mirror rejecting Range gets one normal request on the next attempt.
                file.outputStream().close()
                throw IOException("HTTP 416")
            }
            checkUpdateStatus(status)
            val append = status == 206
            val length = conn.contentLengthLong.takeIf { it >= 0 }
            val total = if (append) {
                val parts = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")
                    .matchEntire(conn.getHeaderField("Content-Range").orEmpty())?.groupValues
                    ?: error("Chybí ověřitelný rozsah stahování.")
                val full = parts[3].toLongOrNull() ?: error("Neplatná velikost APK.")
                check(offset > 0 && full > offset && parts[1].toLongOrNull() == offset &&
                    parts[2].toLongOrNull() == full - 1 && (length == null || length == full - offset)) {
                    "Server neposlal požadovanou část APK."
                }
                full
            } else length
            check(total == null || total <= apkLimit) { "APK je příliš velké." }
            var bytes = if (append) offset else 0L
            val capacity = file.parentFile?.usableSpace ?: 0L
            check(total == null || capacity == 0L || capacity + offset >= total) {
                "Pro aktualizaci není dost místa. Uvolni prostor a zkus to znovu."
            }
            conn.inputStream.use { input ->
                java.io.FileOutputStream(file,append).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        bytes += count
                        check(bytes <= (total ?: apkLimit)) { "APK překročilo očekávanou velikost." }
                        output.write(buffer,0,count)
                        progress(attempt,bytes,total)
                    }
                }
            }
            if (bytes < 10_000 || (total != null && bytes < total)) throw EOFException()
        } finally {
            conn.disconnect()
        }
    }
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer,0,count)
        }
    }
    check(expected == digest.digest().joinToString("") { "%02x".format(it) }) {
        "Kontrolní součet APK nesouhlasí."
    }
}
