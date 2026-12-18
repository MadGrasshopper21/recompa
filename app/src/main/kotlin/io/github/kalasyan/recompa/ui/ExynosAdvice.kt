package io.github.kalasyan.recompa.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kalasyan.recompa.R
import io.github.kalasyan.recompa.core.catalog.Port
import io.github.kalasyan.recompa.core.device.Exynos2400
import io.github.kalasyan.recompa.core.device.Exynos2400.Advisory

/** Exynos 2400 notes on a port's page: what its renderer means here and how it runs on this chip. */
@Composable
internal fun ChipAdvice(port: Port) {
    val advice = Exynos2400.advisories(port, rememberOnExynos2400())
    if (advice.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        advice.forEach { a ->
            when (a) {
                Advisory.VulkanOnXclipse ->
                    Line(Icons.Filled.Info, stringResource(R.string.exynos_vulkan), MaterialTheme.colorScheme.onSurfaceVariant)
                Advisory.NoChipReports ->
                    Line(Icons.Filled.Info, stringResource(R.string.exynos_no_reports), MaterialTheme.colorScheme.onSurfaceVariant)
                is Advisory.MostlyBroken ->
                    Line(
                        Icons.Filled.Warning,
                        pluralStringResource(R.plurals.exynos_mostly_broken, a.reports.total, a.reports.broken, a.reports.total),
                        MaterialTheme.colorScheme.error,
                    )
                is Advisory.ReportedWorking ->
                    Line(
                        Icons.Filled.CheckCircle,
                        pluralStringResource(
                            R.plurals.exynos_working, a.reports.total,
                            a.reports.great + a.reports.playable, a.reports.total,
                        ),
                        MaterialTheme.colorScheme.primary,
                    )
            }
        }
    }
}

@Composable
private fun Line(icon: ImageVector, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
