package io.github.kalasyan.recompa.core

import io.github.kalasyan.recompa.core.catalog.DeviceReport
import io.github.kalasyan.recompa.core.catalog.Fork
import io.github.kalasyan.recompa.core.catalog.Gpu
import io.github.kalasyan.recompa.core.catalog.Port
import io.github.kalasyan.recompa.core.catalog.Release
import io.github.kalasyan.recompa.core.catalog.ReleaseAsset
import io.github.kalasyan.recompa.core.catalog.Requirements
import io.github.kalasyan.recompa.core.device.Exynos2400
import io.github.kalasyan.recompa.core.device.Exynos2400.Advisory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Exynos2400Test {
    private val adreno = Gpu("adreno-7xx", "Adreno 7xx", "Adreno \\(TM\\) 7")

    private fun port(vulkan: Boolean, reports: List<DeviceReport>) = Port(
        id = "demo", name = "Demo", game = "Demo", originalPlatform = "n64", type = "recomp",
        forks = listOf(
            Fork(
                repo = "someone/demo",
                assetPattern = "\\.apk$",
                release = Release(tag = "v1", name = "v1", asset = ReleaseAsset(name = "demo.apk", url = "https://e/a")),
            ),
        ),
        requirements = Requirements(listOf("arm64-v8a"), 28, vulkan = vulkan),
        reports = reports,
    )

    @Test fun `detects the chip by GPU, SoC or model`() {
        assertTrue(Exynos2400.matches("Samsung Xclipse 940", null, null))
        assertTrue(Exynos2400.matches(null, "s5e9945", null))
        assertTrue(Exynos2400.matches(null, null, "SM-S921B"))
        assertTrue(Exynos2400.matches(null, null, "Samsung SM-S926N"))
        assertFalse(Exynos2400.matches("Adreno (TM) 750", "SM8650", "SM-S928B"))
        assertFalse(Exynos2400.matches("Samsung Xclipse 920", "s5e9925", "SM-S901B"))
    }

    @Test fun `names the phone`() {
        assertEquals("Galaxy S24+", Exynos2400.phoneName("SM-S926B"))
        assertEquals(null, Exynos2400.phoneName("SM-S928B"))
    }

    @Test fun `adds the fallback family only when the catalog has none for the 940`() {
        assertEquals(listOf(adreno, Exynos2400.FALLBACK_GPU), Exynos2400.withFallback(listOf(adreno), "Samsung Xclipse 940"))
        val own = Gpu("xclipse", "Xclipse", "Xclipse")
        assertEquals(listOf(own), Exynos2400.withFallback(listOf(own), "Samsung Xclipse 940"))
        assertEquals(listOf(adreno), Exynos2400.withFallback(listOf(adreno), "Adreno (TM) 740"))
    }

    @Test fun `sums only reports from Exynos 2400 phones`() {
        val reports = listOf(
            DeviceReport("Samsung SM-S921B", great = 2, broken = 1),
            DeviceReport("Samsung SM-S731B", playable = 1),
            DeviceReport("AYN Thor", great = 9),
        )
        val mine = Exynos2400.reportsFromChip(reports)
        assertEquals(2, mine.phones)
        assertEquals(4, mine.total)
        assertEquals(1, mine.broken)
    }

    @Test fun `advises only on this chip`() {
        val p = port(vulkan = true, reports = listOf(DeviceReport("Samsung SM-S921B", broken = 3, great = 1)))
        assertEquals(emptyList(), Exynos2400.advisories(p, onThisChip = false))
        val advice = Exynos2400.advisories(p, onThisChip = true)
        assertEquals(Advisory.VulkanOnXclipse, advice[0])
        assertTrue(advice[1] is Advisory.MostlyBroken)
        assertEquals(listOf(Advisory.NoChipReports), Exynos2400.advisories(port(vulkan = false, reports = emptyList()), true))
    }
}
