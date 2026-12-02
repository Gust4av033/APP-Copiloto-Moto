package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.presentation.theme.CockpitType
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel

@Composable
fun CockpitMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    iconRes: Int? = null
) {
    GlassPanel(modifier = modifier.heightIn(min = Glass.tileMinHeight), mode = GlassMode.LITE) {
        Column(Modifier.fillMaxWidth().padding(Glass.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                iconRes?.let {
                    Icon(painterResource(it), null, Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                Row(verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(value, style = CockpitType.MetricValue())
                    unit?.let {
                        Text(it, style = CockpitType.MetricUnit(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp))
                    }
                }
            }
            Text(label, style = CockpitType.TileSubtitle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun CockpitActionTile(
    iconRes: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    GlassPanel(
        modifier = modifier.heightIn(min = Glass.tileMinHeight)
            .semantics {
                role = Role.Button
                if (!enabled) disabled()
            },
        mode = GlassMode.LITE,
        onClick = if (enabled) onClick else null
    ) {
        Column(Modifier.fillMaxWidth().padding(Glass.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconTile(iconRes)
                Spacer(Modifier.weight(1f))
                badge?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.clip(Glass.pillShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .78f))
                            .padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
            Text(title, style = CockpitType.TileTitle(),
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() })
            Text(subtitle, style = CockpitType.TileSubtitle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

data class CockpitActionItem(
    val key: String,
    val iconRes: Int,
    val title: String,
    val subtitle: String,
    val badge: String? = null,
    val enabled: Boolean = true
)

@Composable
fun CockpitActionGrid(
    items: List<CockpitActionItem>,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    onAction: (CockpitActionItem) -> Unit
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fontScale = LocalConfiguration.current.fontScale
        val effectiveColumns = when {
            fontScale >= 1.6f -> 1
            maxWidth < 320.dp -> 1
            else -> columns.coerceAtLeast(1)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Glass.cardGap)) {
            items.chunked(effectiveColumns).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Glass.cardGap)) {
                    rowItems.forEach { item ->
                        CockpitActionTile(
                            iconRes = item.iconRes,
                            title = item.title,
                            subtitle = item.subtitle,
                            badge = item.badge,
                            enabled = item.enabled,
                            onClick = { onAction(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(effectiveColumns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun CockpitKeyValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface)
    }
}
