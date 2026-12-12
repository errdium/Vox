package com.example.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AdaptiveWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Immutable
data class AdaptiveLayoutMetrics(
    val maxWidth: Dp,
    val maxHeight: Dp,
    val widthClass: AdaptiveWidthClass,
    val isLandscape: Boolean,
    val isCompactHeight: Boolean
) {
    val isTabletOrWide: Boolean get() = widthClass != AdaptiveWidthClass.COMPACT
    val isExpanded: Boolean get() = widthClass == AdaptiveWidthClass.EXPANDED
    val useTwoPane: Boolean get() = maxWidth >= 660.dp
    val usePermanentSidebar: Boolean get() = maxWidth >= 840.dp && maxHeight >= 460.dp
}

@Composable
fun AdaptiveContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(AdaptiveLayoutMetrics) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthClass = when {
            maxWidth >= 840.dp -> AdaptiveWidthClass.EXPANDED
            maxWidth >= 600.dp -> AdaptiveWidthClass.MEDIUM
            else -> AdaptiveWidthClass.COMPACT
        }
        val metrics = AdaptiveLayoutMetrics(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            widthClass = widthClass,
            isLandscape = maxWidth > maxHeight,
            isCompactHeight = maxHeight < 520.dp
        )
        content(metrics)
    }
}
