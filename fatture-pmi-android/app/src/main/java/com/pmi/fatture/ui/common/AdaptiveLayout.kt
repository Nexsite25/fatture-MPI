package com.pmi.fatture.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pmi.fatture.ui.theme.BrandSeparator

/** Material-aligned width classes used across the app. */
enum class WidthSizeClass { Compact, Medium, Expanded }

val LocalWidthSizeClass = compositionLocalOf { WidthSizeClass.Compact }

fun widthSizeClass(maxWidth: Dp): WidthSizeClass = when {
    maxWidth < 600.dp -> WidthSizeClass.Compact
    maxWidth < 840.dp -> WidthSizeClass.Medium
    else -> WidthSizeClass.Expanded
}

/** Centers form/detail content and caps line length on tablet/pad. */
@Composable
fun ContentWidth(
    maxWidth: Dp = 720.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth()) { content() }
    }
}

/**
 * List | detail split on Expanded; on Compact/Medium only the list is shown unless
 * [forceDetail] is true (then only the detail pane fills the space).
 */
@Composable
fun ListDetailLayout(
    selected: Boolean,
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listWeight: Float = 0.42f
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val expanded = maxWidth >= 840.dp
        when {
            expanded -> {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(listWeight).fillMaxHeight()) { list() }
                    VerticalDivider(color = BrandSeparator)
                    Box(Modifier.weight(1f - listWeight).fillMaxHeight().padding(horizontal = 8.dp)) {
                        if (selected) {
                            ContentWidth { detail() }
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.Text(
                                    "Seleziona un elemento dall'elenco",
                                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            selected -> {
                ContentWidth(modifier = Modifier.fillMaxSize()) { detail() }
            }
            else -> list()
        }
    }
}

@Composable
fun SectionDivider() {
    HorizontalDivider(color = BrandSeparator, modifier = Modifier.padding(vertical = 8.dp))
}
