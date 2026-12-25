package com.menash.myself.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Motion
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money

/** The shekel sign small and dim beside its number, so the number is read first. The text itself is unchanged. */
internal fun quietCurrency(text: String, dim: Color): AnnotatedString = buildAnnotatedString {
    text.forEach { char ->
        if (char == '₪' || char == '$') withStyle(SpanStyle(color = dim, fontSize = 0.58.em)) { append(char) } else append(char)
    }
}

/**
 * Counts up to [target] the first time a screen shows it, then moves from the old value to a new one.
 * With reduced motion the value is there at once.
 */
@Composable
internal fun countUp(target: Long): Long {
    val duration = Motion.duration(COUNT_MILLIS)
    var from by rememberSaveable { mutableStateOf(0L) }
    val share = remember(target) { Animatable(if (duration == 0 || from == target) 1f else 0f) }
    val start = remember(target) { from }
    LaunchedEffect(target, duration) {
        if (duration == 0) share.snapTo(1f) else share.animateTo(1f, tween(duration, easing = FastOutSlowInEasing))
        from = target
    }
    return if (share.value >= 1f) target else start + ((target - start) * share.value.toDouble()).toLong()
}

private const val COUNT_MILLIS = 650

/** The one number a screen answers with. [format] prints every step of the count; a screen reader hears only the last. */
@Composable
fun BigFigure(
    value: Long,
    format: (Long) -> String,
    modifier: Modifier = Modifier,
    style: TextStyle = AppType.figure,
    color: Color = Color.Unspecified,
) {
    val colors = MaterialTheme.appColors
    val shown = countUp(value)
    val final = AnnotatedString(format(value))
    Text(
        text = quietCurrency(format(shown), colors.textSecondary),
        style = style,
        color = if (color == Color.Unspecified) colors.textPrimary else color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.clearAndSetSemantics { text = final },
    )
}

@Composable
fun MoneyFigure(
    money: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = AppType.figure,
    includeAgorot: Boolean = false,
    color: Color = if (money.isNegative()) MaterialTheme.appColors.danger else Color.Unspecified,
) = BigFigure(money.agorot, { MoneyFormatter.format(Money(it), includeAgorot) }, modifier, style, color)
