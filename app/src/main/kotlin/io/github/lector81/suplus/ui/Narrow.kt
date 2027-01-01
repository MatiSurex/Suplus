package io.github.lector81.suplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Telefon trzymany pionowo: pasek zakladek na dole i wszystko w jednej kolumnie. */
internal val LocalNarrow = compositionLocalOf { false }

/** Szerokosc ekranu w jednostkach ukladu. W pionie tyle, zeby napisy byly tej samej wielkosci co na telefonie poziomo. */
internal const val WIDE = 1280f
internal const val NARROW = 580f

internal fun isNarrow(width: Dp, height: Dp) = width < 600.dp && height > width

/** Elementy w jednym rzedzie, a w pionie w tylu, ile trzeba. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Flow(gap: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    if (LocalNarrow.current) FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap), itemVerticalAlignment = Alignment.CenterVertically) { content() }
    else Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) { content() }

/** Dwie kolumny obok siebie, a w pionie jedna pod druga. */
@Composable
internal fun Halves(gap: Dp, first: Float = 1f, left: @Composable () -> Unit, right: @Composable () -> Unit) =
    if (LocalNarrow.current) Column(verticalArrangement = Arrangement.spacedBy(gap)) { left(); right() }
    else Row(horizontalArrangement = Arrangement.spacedBy(gap)) { Box(Modifier.weight(first)) { left() }; Box(Modifier.weight(1f)) { right() } }

/** Opis i przyciski ustawienia w pionie: obok siebie, gdy przyciski sa waskie, inaczej pod opisem. */
@Composable
internal fun NarrowLine(text: @Composable () -> Unit, content: @Composable () -> Unit) = Layout({
    Box { text() }
    Flow(10.dp) { content() }
}, Modifier.fillMaxWidth()) { (t, b), c ->
    val gap = 14.dp.roundToPx()
    val want = b.maxIntrinsicWidth(Constraints.Infinity)
    val side = want <= c.maxWidth * 2 / 5
    val buttons = b.measure(Constraints(maxWidth = c.maxWidth))
    val label = t.measure(Constraints(maxWidth = if (side && want > 0) c.maxWidth - buttons.width - gap else c.maxWidth))
    if (side) maxOf(label.height, buttons.height, 48.dp.roundToPx()).let { h -> layout(c.maxWidth, h) { label.place(0, (h - label.height) / 2); buttons.place(c.maxWidth - buttons.width, (h - buttons.height) / 2) } }
    else layout(c.maxWidth, label.height + gap + buttons.height) { label.place(0, 0); buttons.place(0, label.height + gap) }
}
