package com.menash.myself.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors

/** Two amounts of one period. [missing] draws a flat mark instead of a zero. [description] is read aloud. */
data class ColumnPair(val key: String, val label: String, val first: Long, val second: Long, val description: String, val missing: Boolean = false)

/** Periods side by side, two columns each, sharing one scale. Tapping one selects it; the rest step back. */
@Composable
fun PairColumns(pairs: List<ColumnPair>, selectedKey: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier, testTag: String = "pair_columns") {
    val colors = MaterialTheme.appColors
    val most = pairs.maxOfOrNull { maxOf(it.first, it.second) }?.coerceAtLeast(1) ?: return
    Row(modifier.fillMaxWidth().testTag(testTag), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        pairs.forEach { pair ->
            val on = pair.key == selectedKey
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(pair.key) })
                    .semantics(mergeDescendants = true) { contentDescription = pair.description }
                    .testTag("${testTag}_${pair.key}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                Row(Modifier.height(84.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    if (pair.missing) {
                        Box(Modifier.width(34.dp).height(3.dp).clip(AppShapes.pill).background(colors.cardBorder))
                    } else {
                        Bar(pair.first, most, if (on) AreaTone.Teal.color else AreaTone.Teal.low)
                        Bar(pair.second, most, if (on) AreaTone.Amber.color else AreaTone.Amber.low)
                    }
                }
                Text(pair.label, style = AppType.caption, color = if (on) colors.textPrimary else colors.textSecondary, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun Bar(value: Long, most: Long, color: Color) = Box(
    Modifier.width(16.dp).fillMaxHeight((value / most.toFloat()).coerceIn(0.03f, 1f))
        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(color),
)
