package com.menash.myself.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Motion
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.designsystem.theme.tabular

/*
 * The cards every data screen is built from (docs/design/PRESENTATION.md): one answer first, then what is
 * behind it. They know nothing about money or hours; a screen hands them text, shares and colours.
 */

/** A plain card. With [onClick] the whole card is one button. */
@Composable
fun DataCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    background: Color = MaterialTheme.appColors.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    val place = remember { CardPlace() }
    val click = onClick?.let { expandingClick(place, it) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.card)
            .background(background)
            .then(if (click != null) Modifier.placedIn(place).clickable(role = Role.Button, onClick = click) else Modifier)
            .padding(horizontal = 18.dp, vertical = Spacing.s16),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** An icon in its area's colour and a short name. [open] adds the mark of a card that leads somewhere. */
@Composable
fun AreaLabel(icon: ImageVector, text: String, tone: AreaTone, modifier: Modifier = Modifier, open: Boolean = false) {
    val colors = MaterialTheme.appColors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Icon(icon, contentDescription = null, tint = tone.color, modifier = Modifier.size(20.dp))
        Text(text, style = AppType.caption, color = colors.textPrimary, modifier = Modifier.weight(1f))
        if (open) OpenMark()
    }
}

@Composable
private fun OpenMark() = Icon(
    Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
    tint = MaterialTheme.appColors.textSecondary, modifier = Modifier.size(20.dp),
)

/** The heading of a group. Its action is an icon; [actionLabel] is what a screen reader says. */
@Composable
fun GroupTitle(
    text: String,
    modifier: Modifier = Modifier,
    actionIcon: ImageVector? = null,
    actionLabel: String? = null,
    actionTag: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.appColors
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp).padding(start = Spacing.s4), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = AppType.section, color = colors.textPrimary, modifier = Modifier.weight(1f).semantics { heading() })
        if (actionIcon != null && onAction != null) {
            IconButton(onClick = onAction, modifier = if (actionTag != null) Modifier.testTag(actionTag) else Modifier) {
                Icon(actionIcon, contentDescription = actionLabel, tint = colors.accent)
            }
        }
    }
}

/** One thing worth knowing now. Shown only when there is one. */
@Composable
fun KnowCard(text: String, modifier: Modifier = Modifier, detail: String? = null, icon: ImageVector = Icons.Outlined.AutoAwesome, onClick: (() -> Unit)? = null) {
    val colors = MaterialTheme.appColors
    DataCard(modifier = modifier, onClick = onClick, background = colors.warningSoft) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = colors.warning, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                Text(text, style = AppType.body, color = colors.textPrimary)
                if (detail != null) Text(detail, style = AppType.caption, color = colors.textSecondary)
            }
            if (onClick != null) OpenMark()
        }
    }
}

/** What a tile shows: a name, one figure, a small drawing and a sentence. */
class TileSpec(
    val icon: ImageVector,
    val name: String,
    val tone: AreaTone,
    val figure: @Composable () -> Unit,
    val note: String,
    val tag: String,
    val onClick: () -> Unit,
    val drawing: (@Composable () -> Unit)? = null,
)

/** Tiles two in a row, equal in height, that arrive one after the other. */
@Composable
fun TileGrid(tiles: List<TileSpec>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { index, tile -> Tile(tile, rowIndex * 2 + index, Modifier.weight(1f).fillMaxHeight()) }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(tile: TileSpec, order: Int, modifier: Modifier) {
    DataCard(modifier = modifier.arriving(order).testTag(tile.tag), onClick = tile.onClick) {
        AreaLabel(tile.icon, tile.name, tile.tone)
        tile.figure()
        tile.drawing?.invoke()
        Text(tile.note, style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
    }
}

/** Rises into place, each a little after the one before it. Still at once with reduced motion. */
@Composable
fun Modifier.arriving(order: Int): Modifier {
    val duration = Motion.duration(ARRIVE_MILLIS)
    val share = remember { Animatable(if (duration == 0) 1f else 0f) }
    LaunchedEffect(Unit) { if (duration > 0) share.animateTo(1f, tween(duration, delayMillis = order * 55, easing = Motion.easing)) }
    return graphicsLayer {
        alpha = share.value
        translationY = (1f - share.value) * 24.dp.toPx()
    }
}

private const val ARRIVE_MILLIS = 320

/** One bar of a ranking: a name, its amount, its share of the longest one, and how it compares to usual. */
@Composable
fun RankedBar(
    label: String,
    value: String,
    share: Float,
    modifier: Modifier = Modifier,
    color: Color = AreaTone.Teal.color,
    note: String? = null,
    noteColor: Color? = null,
    valueColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.appColors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (onClick != null) 48.dp else 0.dp)
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.s4),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalAlignment = Alignment.Bottom) {
            Text(label, style = AppType.body, color = colors.textPrimary, modifier = Modifier.weight(1f))
            Text(quietCurrency(value, colors.textSecondary), style = AppType.body.tabular(), color = valueColor ?: colors.textPrimary)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(AppShapes.pill).background(colors.cardBorder)) {
            if (share > 0f) Box(Modifier.fillMaxWidth(share.coerceIn(0.01f, 1f)).fillMaxHeight().clip(AppShapes.pill).background(color))
        }
        if (note != null) Text(note, style = AppType.caption, color = noteColor ?: colors.textSecondary)
    }
}

/** Small columns without numbers; the tallest sets the scale. [highlight] is the one in full colour. */
@Composable
fun MiniColumns(values: List<Long>, tone: AreaTone, modifier: Modifier = Modifier, highlight: Int? = null) {
    val most = values.maxOrNull()?.coerceAtLeast(1) ?: return
    Row(modifier.fillMaxWidth().height(32.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.s4), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { index, value ->
            val color = if (highlight == null || highlight == index) tone.color else tone.low
            Box(
                Modifier.weight(1f).fillMaxHeight((value.coerceAtLeast(0) / most.toFloat()).coerceIn(0.05f, 1f))
                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color),
            )
        }
    }
}

/** A dot of colour and a name, the key of a [SplitBar]. */
@Composable
fun ColorKey(text: String, color: Color, modifier: Modifier = Modifier, value: String? = null) {
    val colors = MaterialTheme.appColors
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        Box(Modifier.size(10.dp).clip(AppShapes.pill).background(color))
        Column {
            Text(text, style = AppType.caption, color = colors.textSecondary)
            if (value != null) Text(quietCurrency(value, colors.textSecondary), style = AppType.body.tabular(), color = colors.textPrimary)
        }
    }
}
