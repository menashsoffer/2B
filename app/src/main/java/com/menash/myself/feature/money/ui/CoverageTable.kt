package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.domain.CoverageMatrix
import com.menash.myself.feature.money.domain.CoverageRow

/** Who is covered for what: a mark is one policy, a number is several, nothing is no cover. */
@Composable
internal fun CoverageTable(matrix: CoverageMatrix) {
    if (matrix.rows.isEmpty()) return
    val colors = MaterialTheme.appColors
    GroupTitle(stringResource(R.string.insurance_matrix))
    DataCard(Modifier.testTag("insurance_matrix")) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            Box(Modifier.weight(1f))
            matrix.people.forEach { person ->
                Text(
                    person, style = AppType.caption, color = colors.textSecondary, textAlign = TextAlign.Center, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.width(columnWidth(matrix)),
                )
            }
        }
        matrix.rows.forEach { row -> CoverageLine(row, matrix) }
        Quiet(stringResource(R.string.insurance_matrix_note))
    }
}

/** Two people get room for their names; a whole family still fits beside the coverage. */
private fun columnWidth(matrix: CoverageMatrix) = if (matrix.people.size <= 3) 64.dp else 36.dp

@Composable
private fun CoverageLine(row: CoverageRow, matrix: CoverageMatrix) {
    val name = coverageLabel(row.coverage)
    val who = matrix.people.zip(row.counts).filter { it.second > 0 }.map { (person, count) ->
        if (count > 1) stringResource(R.string.insurance_matrix_twice, person, count) else person
    }.joinToString(", ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = "$name: $who" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        Text(name, style = AppType.caption, color = MaterialTheme.appColors.textPrimary, modifier = Modifier.weight(1f))
        row.counts.forEach { count -> Box(Modifier.width(columnWidth(matrix)), contentAlignment = Alignment.Center) { Mark(count) } }
    }
}

@Composable
private fun Mark(count: Int) {
    val colors = MaterialTheme.appColors
    when {
        count == 0 -> Box(Modifier.size(6.dp).clip(AppShapes.pill).background(colors.cardBorder))
        count == 1 -> Icon(Icons.Outlined.Check, contentDescription = null, tint = AreaTone.Pink.color, modifier = Modifier.size(20.dp))
        else -> Box(Modifier.size(28.dp).clip(AppShapes.pill).background(colors.warningSoft), contentAlignment = Alignment.Center) {
            Text(count.toString(), style = AppType.caption, color = colors.warning)
        }
    }
}
