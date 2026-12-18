package io.github.kalasyan.recompa.data

import io.github.kalasyan.recompa.core.catalog.Driver
import io.github.kalasyan.recompa.core.catalog.DriverAsset
import io.github.kalasyan.recompa.core.catalog.DriverFork
import io.github.kalasyan.recompa.core.catalog.DriverRelease
import io.github.kalasyan.recompa.core.device.Exynos2400
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray

/**
 * radv-xclipse (Mesa RADV ported to Samsung Xclipse GPUs) as a driver entry, read straight from
 * its GitHub releases when the catalog has no driver for the Xclipse 940.
 *
 * Experimental on purpose: upstream lists the Xclipse 920 and 530 as supported, not the 940.
 * Downloads go through [DriverManager] like any catalog driver: saved to
 * Download/Recompa/drivers/radv-xclipse/, never installed. Only ports with a custom-driver
 * importer can use it; everything else keeps Samsung's driver.
 */
object XclipseDriverSource {
    const val ID = "radv-xclipse"
    private const val REPO = "JimVulkan/radv-xclipse"

    @Volatile private var cached: Driver? = null
    @Volatile private var fetched = false

    /** The driver with every published ZIP, or null when there are none or GitHub can't be reached. */
    suspend fun load(): Driver? = withContext(Dispatchers.IO) {
        if (fetched) return@withContext cached
        val releases = runCatching { fetchReleases() }.getOrNull() ?: return@withContext null
        fetched = true
        cached = releases.takeIf { it.isNotEmpty() }?.let { driver(it) }
        cached
    }

    private fun fetchReleases(): List<DriverRelease> {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$REPO/releases?per_page=20")
            .header("Accept", "application/vnd.github+json")
            .build()
        Http.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("HTTP ${response.code}")
            val array = JSONArray(response.body?.string() ?: "[]")
            return (0 until array.length()).mapNotNull { i ->
                val r = array.getJSONObject(i)
                if (r.optBoolean("draft")) return@mapNotNull null
                val assets = r.optJSONArray("assets") ?: return@mapNotNull null
                // The Android package, not the Wayland/glibc builds the same release may carry.
                val zip = (0 until assets.length()).map { assets.getJSONObject(it) }
                    .filter { it.optString("name").endsWith(".zip", ignoreCase = true) }
                    .sortedBy { a -> listOf("wayland", "glibc", "linux").count { a.optString("name").contains(it, ignoreCase = true) } }
                    .firstOrNull() ?: return@mapNotNull null
                DriverRelease(
                    tag = r.getString("tag_name"),
                    name = r.optString("name").takeIf { it.isNotBlank() },
                    publishedAt = r.optString("published_at").takeIf { it.isNotBlank() },
                    asset = DriverAsset(
                        name = zip.getString("name"),
                        url = zip.getString("browser_download_url"),
                        size = zip.optLong("size").takeIf { it > 0 },
                        // GitHub publishes "sha256:<hex>" for newer uploads; DriverManager checks it.
                        sha256 = zip.optString("digest").removePrefix("sha256:").takeIf { it.length == 64 },
                    ),
                )
            }
        }
    }

    private fun driver(releases: List<DriverRelease>) = Driver(
        id = ID,
        name = "RADV for Xclipse (experimental)",
        vendor = "JimVulkan",
        gpus = listOf(Exynos2400.FALLBACK_GPU.id),
        description = "Open-source Mesa RADV Vulkan driver ported to Samsung Xclipse GPUs. " +
            "Upstream supports the Xclipse 920 and 530; the 940 in the Exynos 2400 is not on its list yet.",
        instructionsMd = """
            Experimental on the Exynos 2400. Samsung's own driver stays the default.

            - Works only in apps that can load a custom Vulkan driver from a ZIP (several emulators and some recomp ports).
            - Import the ZIP from **Download/Recompa/drivers/radv-xclipse/** in that app's driver settings, then restart it.
            - If the app freezes or shows a black screen, switch back to the system driver in the same menu.
            - Ports without a driver option can't use it; nothing changes for them.
        """.trimIndent(),
        forks = listOf(
            DriverFork(
                repo = REPO,
                channel = "experimental",
                release = releases.first(),
                history = releases.drop(1),
            ),
        ),
    )
}
