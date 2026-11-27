package com.besha.recallai.feature.viewer.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.model.PageRect
import java.io.File

/**
 * One PDF page, fit inside the available space, with pinch-to-zoom and pan (1×–4×; double tap resets).
 * [highlights] are drawn over the page in the search-highlight colour. [zoomResetKey] changes to reset
 * the zoom from outside (the top bar button). The page is re-rendered sharper when zoomed in.
 */
@Composable
internal fun PdfPageView(
    path: String,
    page: Int,
    highlights: List<PageRect>,
    zoomResetKey: Int,
    onOpened: (pageCount: Int) -> Unit,
    onUnreadable: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val renderer = remember(path) { PdfPageRenderer(File(path)) }
    DisposableEffect(renderer) { onDispose { renderer.close() } }

    var isOpen by remember(renderer) { mutableStateOf(false) }
    LaunchedEffect(renderer) {
        val count = renderer.open()
        if (count == null || count == 0) onUnreadable() else {
            isOpen = true
            onOpened(count)
        }
    }

    var scale by remember(page, zoomResetKey) { mutableStateOf(1f) }
    var offset by remember(page, zoomResetKey) { mutableStateOf(Offset.Zero) }
    // Sharper bitmap once zoomed in; buckets keep re-rendering rare during a pinch.
    val renderScale = when {
        scale > 2.2f -> 3f
        scale > 1.3f -> 2f
        else -> 1f
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        var rendered by remember(renderer, page) { mutableStateOf<RenderedPage?>(null) }
        LaunchedEffect(isOpen, page, widthPx, renderScale) {
            if (isOpen) renderer.render(page, (widthPx * renderScale).toInt())?.let { rendered = it }
        }

        val current = rendered
        if (current == null) {
            CircularProgressIndicator()
        } else {
            val highlightColor = RecallTheme.extendedColors.highlight.copy(alpha = 0.55f)
            Box(
                modifier = Modifier
                    .padding(12.dp)
                    .aspectRatio(1f / current.aspectRatio, matchHeightConstraintsFirst = current.aspectRatio > maxHeight / maxWidth)
                    .pointerInput(page, zoomResetKey) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 4f)
                            val maxX = size.width * (scale - 1f) / 2f
                            val maxY = size.height * (scale - 1f) / 2f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    }
                    .pointerInput(page, zoomResetKey) {
                        detectTapGestures(onDoubleTap = {
                            scale = 1f
                            offset = Offset.Zero
                        })
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            ) {
                Image(
                    bitmap = current.bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
                if (highlights.isNotEmpty()) {
                    Canvas(Modifier.fillMaxSize()) {
                        highlights.forEach { rect ->
                            drawRoundRect(
                                color = highlightColor,
                                topLeft = Offset(rect.left * size.width - 2f, rect.top * size.height),
                                size = Size(
                                    width = (rect.right - rect.left) * size.width + 4f,
                                    height = (rect.bottom - rect.top) * size.height,
                                ),
                                cornerRadius = CornerRadius(4.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
    }
}
