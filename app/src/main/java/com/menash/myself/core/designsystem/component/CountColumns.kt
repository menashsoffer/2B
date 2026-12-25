package com.menash.myself.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors

/** One column: the text above it, the text under it, its size, and whether it is one of the strong ones. */
data class CountColumn(val label: String, val value: Long, val shown: String?, val strong: Boolean = true)

/** Columns with their own numbers, for a few groups. A screen reader hears [description] instead. */
@Composable
fun CountColumns(columns: List<CountColumn>, tone: AreaTone, description: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.appColors
    val most = columns.maxOfOrNull { it.value }?.coerceAtLeast(1) ?: return
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(if (columns.size > 8) 3.dp else Spacing.s8),
    ) {
        columns.forEach { column ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
                Column(Modifier.height(112.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (column.shown != null) Text(column.shown, style = AppType.caption, color = colors.textPrimary, maxLines = 1)
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight((column.value / most.toFloat()).coerceIn(0.03f, 1f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (column.value == 0L) colors.cardBorder else if (column.strong) tone.color else tone.low),
                        )
                    }
                }
                Text(column.label, style = AppType.caption, color = colors.textSecondary, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}
