package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

@Composable
fun IconTile(iconRes: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(Glass.iconTileSize).clip(CircleShape)
        .background(Glass.iconTint()),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(iconRes), null, Modifier.size(Glass.iconSize),
            tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun GlassIconButton(iconRes: Int, description: String, enabled: Boolean = true,
    selected: Boolean = false, loading: Boolean = false,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val loadingLabel = androidx.compose.ui.res.stringResource(com.gust4av033.appcopilotomoto.R.string.common_loading)
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled && !loading) Glass.pressScale else 1f, label = "icon press")
    Box(modifier.size(Glass.iconButtonSize)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(CircleShape)
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = Glass.selectedSurfaceAlpha)
            else Glass.surface())
        .border(Glass.rimWidth, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .72f)
            else Glass.outline(), CircleShape)
        .clickable(enabled = enabled && !loading, role = Role.Button,
            interactionSource = interaction, indication = null, onClick = onClick)
        .semantics {
            this.selected = selected
            if (loading) stateDescription = loadingLabel
        },
        contentAlignment = Alignment.Center) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp),
            strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
        else Icon(painterResource(iconRes), description, Modifier.size(Glass.iconSize),
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurface
            })
    }
}

@Composable
fun PageIndicator(page: Int, count: Int, modifier: Modifier = Modifier) {
    val glow = Glass.accent()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            val active = index == page
            Box(Modifier.size(width = if (active) Glass.pageActiveWidth else Glass.pageDot,
                height = Glass.pageDot).drawBehind {
                    if (active) drawCircle(Brush.radialGradient(listOf(
                        glow.copy(alpha = Glass.pageGlowAlpha), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f), radius = size.width),
                        radius = size.width, center = Offset(size.width / 2f, size.height / 2f))
                }.clip(CircleShape)
                .background(if (active) Brush.horizontalGradient(listOf(Glass.primaryGradient().first(), Glass.accent()))
                    else Brush.linearGradient(listOf(MaterialTheme.colorScheme.outline,
                        MaterialTheme.colorScheme.outline))))
        }
    }
}
