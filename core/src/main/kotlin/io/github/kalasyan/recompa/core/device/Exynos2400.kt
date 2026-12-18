package io.github.kalasyan.recompa.core.device

import io.github.kalasyan.recompa.core.catalog.DeviceReport
import io.github.kalasyan.recompa.core.catalog.Gpu
import io.github.kalasyan.recompa.core.catalog.Port

/**
 * Exynos 2400 (Samsung Xclipse 940, AMD RDNA3-based) awareness.
 *
 * The catalog's GPU families and drivers are written mostly for Adreno handhelds. On this
 * chip, Turnip/Adreno driver packages can't load, Vulkan ports run on Samsung's own driver,
 * and players on the same chip are the reports that matter. Everything here is advisory:
 * nothing blocks an install.
 */
object Exynos2400 {
    /** Build.SOC_MODEL on Exynos 2400 phones. */
    const val SOC_MODEL = "s5e9945"

    /** Model number prefixes of phones with an Exynos 2400 or 2400e. */
    val MODEL_PREFIXES: Map<String, String> = linkedMapOf(
        "SM-S921" to "Galaxy S24",
        "SM-S926" to "Galaxy S24+",
        "SM-S721" to "Galaxy S24 FE",
        "SM-S731" to "Galaxy S25 FE",
    )

    /** The family used when the catalog has none that matches this GPU. */
    val FALLBACK_GPU = Gpu(id = "xclipse-940", name = "Samsung Xclipse 940", rendererRegex = "(?i)xclipse\\s*940")

    private val XCLIPSE_940 = Regex("(?i)xclipse\\s*940")
    private val ANY_XCLIPSE = Regex("(?i)xclipse")

    /** Whether this phone is an Exynos 2400 one: the GPU name first, then the SoC, then the model. */
    fun matches(renderer: String?, socModel: String?, model: String?): Boolean =
        (renderer != null && XCLIPSE_940.containsMatchIn(renderer)) ||
            socModel?.trim().equals(SOC_MODEL, ignoreCase = true) ||
            modelPrefix(model) != null

    /** Any Samsung Xclipse GPU (920, 940, 950, 530...). */
    fun isXclipse(renderer: String?): Boolean = renderer != null && ANY_XCLIPSE.containsMatchIn(renderer)

    /** The marketing name for [model] (for example "SM-S921B" -> "Galaxy S24"), or null. */
    fun phoneName(model: String?): String? = modelPrefix(model)?.let { MODEL_PREFIXES[it] }

    private fun modelPrefix(model: String?): String? {
        if (model.isNullOrBlank()) return null
        val upper = model.uppercase()
        return MODEL_PREFIXES.keys.firstOrNull { upper.contains(it) }
    }

    /**
     * The catalog's GPU families, plus [FALLBACK_GPU] when none of them matches [renderer] and
     * it is an Xclipse 940. Without it the drivers page treats the GPU as unknown and can offer
     * Adreno drivers as possible fits.
     */
    fun withFallback(gpus: List<Gpu>, renderer: String?): List<Gpu> {
        if (renderer == null || !XCLIPSE_940.containsMatchIn(renderer)) return gpus
        if (Gpu.familyOf(renderer, gpus) != null) return gpus
        return gpus + FALLBACK_GPU
    }

    /** A port's reports from Exynos 2400 phones, summed. */
    data class ChipReports(val phones: Int, val great: Int, val playable: Int, val broken: Int) {
        val total: Int get() = great + playable + broken
    }

    fun reportsFromChip(reports: List<DeviceReport>): ChipReports {
        val mine = reports.filter { modelPrefix(it.device) != null }
        return ChipReports(
            phones = mine.size,
            great = mine.sumOf { it.great },
            playable = mine.sumOf { it.playable },
            broken = mine.sumOf { it.broken },
        )
    }

    sealed interface Advisory {
        /** The port renders through Vulkan, which on this chip means Samsung's Xclipse driver. */
        data object VulkanOnXclipse : Advisory
        /** Players on this chip report it broken more often than it works. */
        data class MostlyBroken(val reports: ChipReports) : Advisory
        /** Players on this chip report it running well. */
        data class ReportedWorking(val reports: ChipReports) : Advisory
        /** Nobody on this chip has reported it yet. */
        data object NoChipReports : Advisory
    }

    /** What to tell an Exynos 2400 player on [port]'s page; empty on any other phone. */
    fun advisories(port: Port, onThisChip: Boolean): List<Advisory> {
        if (!onThisChip) return emptyList()
        val reports = reportsFromChip(port.reports)
        return buildList {
            if (port.requirements.vulkan) add(Advisory.VulkanOnXclipse)
            when {
                reports.total == 0 -> add(Advisory.NoChipReports)
                reports.broken * 2 > reports.total -> add(Advisory.MostlyBroken(reports))
                else -> add(Advisory.ReportedWorking(reports))
            }
        }
    }
}
