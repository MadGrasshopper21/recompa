package io.github.kalasyan.recompa.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.kalasyan.recompa.RecompaApplication
import io.github.kalasyan.recompa.core.catalog.Driver
import io.github.kalasyan.recompa.core.catalog.Gpu
import io.github.kalasyan.recompa.core.device.Exynos2400
import io.github.kalasyan.recompa.data.DeviceGpu
import io.github.kalasyan.recompa.data.DriverManager
import io.github.kalasyan.recompa.data.XclipseDriverSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The menu's sections: the ports library, emulators and drivers. */
enum class AppSection { HUB, PORTS, EMULATORS, DRIVERS }

@Composable
internal fun rememberDriverManager(): DriverManager {
    val context = LocalContext.current
    return remember { (context.applicationContext as RecompaApplication).drivers }
}

/** The device's GL_RENDERER, read off the main thread; null until then or when it can't be read. */
@Composable
internal fun rememberGpuRenderer(): State<String?> {
    val context = LocalContext.current
    return produceState<String?>(null) {
        value = withContext(Dispatchers.IO) { DeviceGpu.renderer(context.applicationContext) }
    }
}

/** The device's GPU family among the catalog's, or null when unknown. */
internal fun gpuFamily(renderer: String?, gpus: List<Gpu>): Gpu? =
    Gpu.familyOf(renderer, Exynos2400.withFallback(gpus, renderer))

/** Whether this phone has an Exynos 2400 (Xclipse 940); false until the GPU name is read. */
@Composable
internal fun rememberOnExynos2400(): Boolean {
    val renderer by rememberGpuRenderer()
    val soc = remember { if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else android.os.Build.HARDWARE }
    return Exynos2400.matches(renderer, soc, android.os.Build.MODEL)
}

/** radv-xclipse from GitHub, on Exynos 2400 phones only; null elsewhere or until it arrives. */
@Composable
internal fun rememberXclipseDriver(onChip: Boolean): State<Driver?> =
    produceState<Driver?>(null, onChip) { value = if (onChip) XclipseDriverSource.load() else null }

internal fun formatSize(bytes: Long?): String = when {
    bytes == null || bytes <= 0 -> "—"
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    else -> "${bytes / 1024} KB"
}

/** A short date from the catalog's ISO time (2026-11-18T...Z -> 2026-11-18). */
internal fun shortDate(iso: String?): String = iso?.take(10).orEmpty()
