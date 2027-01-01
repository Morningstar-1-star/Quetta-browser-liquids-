package app.quetta.patches.privacy

import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA
import java.io.RandomAccessFile
import java.util.logging.Logger

private val logger = Logger.getLogger("QuettaLiquid")

/**
 * Generates an RFC 2606 `.invalid` hostname with the exact same byte length as [host]
 * so patching raw strings inside native libraries (libchrome.so) never shifts offsets.
 */
private fun deadHost(host: String): String {
    require(host.length >= 10) { "Host too short for same-length replacement: $host" }
    return "b" + "0".repeat(host.length - 9) + ".invalid"
}

private val TELEMETRY_AND_TEST_HOSTS = listOf(
    "online-sentry.quetta.work",
    "test-bcp.quetta.net",
    "test-update.quetta.net",
    "test-sync.quetta.net",
    "test-account.quetta.net",
    "test-omaha.quetta.net",
    "test-qt.quetta.net",
    "bcp.quetta.net",
)

private val OPTIONAL_FAVICON_PROXY_HOSTS = listOf(
    "f.quetta.net",
)

private val OPTIONAL_SUGGESTIONS_HOSTS = listOf(
    "qt.quetta.net",
)

@Suppress("unused")
val neutralizeVendorEndpointsPatch = patch(
    name = "Neutralize Quetta 2.2.8 native endpoints",
    description = "Performs same-length RFC 2606 .invalid replacement in lib/*.so for Quetta 2.2.8 " +
        "telemetry and test hosts (including online-sentry.quetta.work and bcp.quetta.net) while " +
        "leaving component/ad-block updates working by default.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)

    val blockFaviconProxy = booleanOption(
        key = "blockFaviconProxy",
        default = false,
        title = "Block favicon proxy (f.quetta.net)",
        description = "Prevents Quetta from querying f.quetta.net with visited URLs for icons. " +
            "May leave some shortcut/extension icons blank.",
    )

    val blockStartPageSuggestions = booleanOption(
        key = "blockStartPageSuggestions",
        default = false,
        title = "Block start-page suggestions (qt.quetta.net)",
        description = "Disables remote popular sites, wallpapers, and search suggestions from qt.quetta.net.",
    )

    execute {
        val hosts = buildList {
            addAll(TELEMETRY_AND_TEST_HOSTS)
            if (blockFaviconProxy.value == true) addAll(OPTIONAL_FAVICON_PROXY_HOSTS)
            if (blockStartPageSuggestions.value == true) addAll(OPTIONAL_SUGGESTIONS_HOSTS)
        }.sortedByDescending { it.length }

        val pairs = hosts.map { it.toByteArray(Charsets.ISO_8859_1) to deadHost(it).toByteArray(Charsets.ISO_8859_1) }
        var totalHits = 0

        for (entry in listApkEntries("lib/").filter { it.endsWith(".so") }) {
            val file = resourceFile(entry, false)
            totalHits += replaceInPlaceChunked(file, pairs)
        }
        logger.info("Neutralized $totalHits native endpoint occurrence(s) across lib/*.so.")
    }
}

/**
 * Streams through large native libraries (e.g. 216 MB libchrome.so) with a 1 MB buffer so
 * patching works safely on low-RAM Android devices without loading the whole .so into heap.
 */
private fun replaceInPlaceChunked(file: java.io.File, pairs: List<Pair<ByteArray, ByteArray>>): Int {
    if (pairs.isEmpty() || !file.exists()) return 0
    val maxLen = pairs.maxOf { it.first.size }
    val chunkSize = 1024 * 1024
    val buf = ByteArray(chunkSize + maxLen)
    var hits = 0
    val fileLen = file.length()
    RandomAccessFile(file, "rw").use { raf ->
        var pos = 0L
        while (pos < fileLen) {
            raf.seek(pos)
            val toRead = minOf(buf.size.toLong(), fileLen - pos).toInt()
            val read = raf.read(buf, 0, toRead)
            if (read <= 0) break
            var dirty = false
            for ((src, dst) in pairs) {
                var idx = indexOfBytes(buf, read, src, 0)
                while (idx >= 0) {
                    System.arraycopy(dst, 0, buf, idx, dst.size)
                    dirty = true
                    hits++
                    idx = indexOfBytes(buf, read, src, idx + dst.size)
                }
            }
            if (dirty) {
                raf.seek(pos)
                raf.write(buf, 0, read)
            }
            if (pos + read >= fileLen) break
            pos += (read - maxLen).coerceAtLeast(1)
        }
    }
    return hits
}

private fun indexOfBytes(haystack: ByteArray, limit: Int, needle: ByteArray, from: Int): Int {
    val end = limit - needle.size
    outer@ for (i in from..end) {
        for (j in needle.indices) {
            if (haystack[i + j] != needle[j]) continue@outer
        }
        return i
    }
    return -1
}
