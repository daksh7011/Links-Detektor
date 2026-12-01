package dev.slothiesmooth.linksdetektor.designlibrary.molecules

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * Stacks [header] over [body] with [gap] between. The body gets the height left in [viewportHeight], but never less than
 * [minBodyHeight]; the layout is then taller than the viewport, so put it in a vertical scroll.
 * [viewportHeight] must be finite.
 */
@Composable
fun LdHeaderBody(
    viewportHeight: Dp,
    minBodyHeight: Dp,
    gap: Dp,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    body: @Composable () -> Unit,
) {
    Layout(
        content = {
            header()
            body()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        require(viewportHeight.value.isFinite()) { "LdHeaderBody needs a finite viewportHeight, got $viewportHeight" }
        val headerMeasurable = measurables[0]
        val bodyMeasurable = measurables[1]
        val headerPlaceable = headerMeasurable.measure(
            Constraints(constraints.minWidth, constraints.maxWidth, 0, Constraints.Infinity),
        )
        val gapPx = gap.roundToPx()
        val viewportPx = viewportHeight.roundToPx()
        val minBodyPx = minBodyHeight.roundToPx()
        val bodyHeight = maxOf(minBodyPx, viewportPx - headerPlaceable.height - gapPx)
        val bodyPlaceable = bodyMeasurable.measure(
            Constraints(constraints.minWidth, constraints.maxWidth, bodyHeight, bodyHeight),
        )
        val height = headerPlaceable.height + gapPx + bodyPlaceable.height
        layout(maxOf(headerPlaceable.width, bodyPlaceable.width), height) {
            headerPlaceable.placeRelative(0, 0)
            bodyPlaceable.placeRelative(0, headerPlaceable.height + gapPx)
        }
    }
}
