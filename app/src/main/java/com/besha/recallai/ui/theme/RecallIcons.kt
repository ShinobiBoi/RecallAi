package com.besha.recallai.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Icons copied from design/tokens.css (24×24 viewBox, 1.8 stroke, round caps/joins).
 * Use these where the design's own glyph matters (brand spark); Material icons elsewhere.
 */
object RecallIcons {

    val Spark: ImageVector by lazy {
        strokeIcon(
            "Spark",
            "M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9z",
            "M19 16v4M17 18h4",
        )
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight", "M9 5l7 7-7 7")
    }

    val File: ImageVector by lazy {
        strokeIcon(
            "File",
            "M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z",
            "M14 3v5h5M9 13h6M9 17h6",
        )
    }

    val Search: ImageVector by lazy {
        strokeIcon(
            "Search",
            "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z",
            "m20 20-3.5-3.5",
        )
    }

    private fun strokeIcon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            paths.forEach { data ->
                addPath(
                    pathData = PathParser().parsePathString(data).toNodes(),
                    fill = null,
                    stroke = SolidColor(Color.Black), // Tinted by Icon(); the color here is ignored.
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
