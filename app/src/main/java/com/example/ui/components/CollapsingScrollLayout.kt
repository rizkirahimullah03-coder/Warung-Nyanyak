package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * True ketika layar tablet/landscape memiliki tinggi terbatas sehingga header dan jarak
 * antar elemen perlu diperkecil agar lebih banyak item daftar yang terlihat.
 */
val LocalCompactLandscape = compositionLocalOf { false }

/**
 * Layout header yang bisa mengempis (collapsing header) saat daftar di bawahnya digeser ke atas,
 * dan muncul kembali saat digeser ke bawah. Hanya [pinnedContent] yang tetap menempel di atas.
 *
 * Tidak membungkus daftar di dalam verticalScroll, sehingga tidak ada gulir ganda atau tinggi terpotong.
 */
@Composable
fun CollapsingHeaderLayout(
    modifier: Modifier = Modifier,
    pinnedContent: (@Composable () -> Unit)? = null,
    collapsibleContent: @Composable () -> Unit,
    resetKey: Any? = Unit,
    content: @Composable () -> Unit
) {
    var maxCollapsePx by remember { mutableIntStateOf(0) }
    var collapseOffsetPx by rememberSaveable(resetKey) { mutableFloatStateOf(0f) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                if (maxCollapsePx <= 0) return Offset.Zero
                // Geser ke atas (delta < 0): sembunyikan header terlebih dahulu
                if (delta < 0f && collapseOffsetPx > -maxCollapsePx) {
                    val prev = collapseOffsetPx
                    val next = (prev + delta).coerceIn(-maxCollapsePx.toFloat(), 0f)
                    collapseOffsetPx = next
                    return Offset(0f, next - prev)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val delta = available.y
                if (maxCollapsePx <= 0) return Offset.Zero
                // Geser ke bawah (delta > 0): tampilkan kembali header
                if (delta > 0f && collapseOffsetPx < 0f) {
                    val prev = collapseOffsetPx
                    val next = (prev + delta).coerceIn(-maxCollapsePx.toFloat(), 0f)
                    collapseOffsetPx = next
                    return Offset(0f, next - prev)
                }
                return Offset.Zero
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        if (pinnedContent != null) {
            pinnedContent()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                    )
                    maxCollapsePx = placeable.height
                    val clampedOffset = collapseOffsetPx.coerceIn(-placeable.height.toFloat(), 0f)
                    if (clampedOffset != collapseOffsetPx) {
                        collapseOffsetPx = clampedOffset
                    }
                    val visibleHeight = (placeable.height + clampedOffset).roundToInt().coerceAtLeast(0)
                    layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, clampedOffset.roundToInt())
                    }
                }
        ) {
            collapsibleContent()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            content()
        }
    }
}
