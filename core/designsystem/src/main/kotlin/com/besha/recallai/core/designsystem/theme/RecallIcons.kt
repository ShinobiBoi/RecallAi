package com.besha.recallai.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The design's own stroke icons, copied from design/tokens.css (24×24 viewBox, 1.8 stroke,
 * round caps/joins). Circles and rects are rewritten as paths. Use these instead of Material icons.
 */
object RecallIcons {

    val Spark: ImageVector by lazy {
        strokeIcon(
            "Spark",
            "M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9z",
            "M19 16v4M17 18h4",
        )
    }

    val Plus: ImageVector by lazy {
        strokeIcon("Plus", "M12 5v14M5 12h14")
    }

    val Upload: ImageVector by lazy {
        strokeIcon("Upload", "M12 16V4M7 9l5-5 5 5M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3")
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight", "M9 5l7 7-7 7", autoMirror = true)
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back", "M15 5l-7 7 7 7", autoMirror = true)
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

    val Library: ImageVector by lazy {
        strokeIcon(
            "Library",
            "M4 5a2 2 0 0 1 2-2h13v15H6a2 2 0 0 0-2 2z",
            "M4 20a2 2 0 0 0 2 2h13v-4",
        )
    }

    val Chat: ImageVector by lazy {
        strokeIcon("Chat", "M20 12a8 8 0 0 1-11.6 7.1L4 20l1-4.2A8 8 0 1 1 20 12z")
    }

    val User: ImageVector by lazy {
        strokeIcon(
            "User",
            "M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8z",
            "M4 21a8 8 0 0 1 16 0",
        )
    }

    val Mail: ImageVector by lazy {
        strokeIcon(
            "Mail",
            "M6 5h12a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z",
            "M3 8l9 6 9-6",
        )
    }

    val Lock: ImageVector by lazy {
        strokeIcon(
            "Lock",
            "M8 11h8a3 3 0 0 1 3 3v3a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3v-3a3 3 0 0 1 3-3z",
            "M8 11V8a4 4 0 0 1 8 0v3",
        )
    }

    val Eye: ImageVector by lazy {
        strokeIcon("Eye", EYE_OUTLINE, EYE_PUPIL)
    }

    /** The design has no eye-off glyph: the eye with a diagonal slash. */
    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff", EYE_OUTLINE, EYE_PUPIL, "M4 4l16 16")
    }

    val Logout: ImageVector by lazy {
        strokeIcon("Logout", "M10 4H6a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h4M15 8l4 4-4 4M19 12H9", autoMirror = true)
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check", "M5 12.5l4.5 4.5L19 7", strokeWidth = 2f)
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close", "M6 6l12 12M18 6L6 18", strokeWidth = 2f)
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh", "M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7")
    }

    val Alert: ImageVector by lazy {
        strokeIcon("Alert", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M12 7v6M12 16.5v.5")
    }

    val Clock: ImageVector by lazy {
        strokeIcon("Clock", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M12 7v5l3 2")
    }

    val ArrowUp: ImageVector by lazy {
        strokeIcon("ArrowUp", "M12 19V5M6 11l6-6 6 6", strokeWidth = 2f)
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown", "M6 9l6 6 6-6")
    }

    /** Magnifier with a plus (`i-zoom`); the viewer uses it to reset the zoom. */
    val Zoom: ImageVector by lazy {
        strokeIcon("Zoom", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M20 20l-3.5-3.5M8 11h6M11 8v6")
    }

    /** Arrow out of a box (`i-link`): open somewhere else. */
    val OpenExternal: ImageVector by lazy {
        strokeIcon("OpenExternal", "M14 4h6v6M20 4l-9 9M18 14v4a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4")
    }

    /** Two stacked pages (not in the design's set; drawn in the same 24 / 1.8 stroke style). */
    val Copy: ImageVector by lazy {
        strokeIcon(
            "Copy",
            "M9 8h10a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z",
            "M16 8V5a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1v11a1 1 0 0 0 1 1h3",
        )
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash", "M4 7h16M9 7V4.5h6V7M6 7l1 12.5a1.5 1.5 0 0 0 1.5 1.5h7a1.5 1.5 0 0 0 1.5-1.5L18 7M10 11v6M14 11v6")
    }

    /** Collections (M7). */
    val Folder: ImageVector by lazy {
        strokeIcon("Folder", "M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z")
    }

    /** Vertical three dots (the design's `i-more`, filled circles drawn as round-capped dots). */
    val More: ImageVector by lazy {
        strokeIcon("More", "M12 5h.01", "M12 12h.01", "M12 19h.01", strokeWidth = 3f)
    }

    val Edit: ImageVector by lazy {
        strokeIcon("Edit", "M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16z")
    }

    private const val EYE_OUTLINE ="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z"
    private const val EYE_PUPIL = "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z"

    private fun strokeIcon(
        name: String,
        vararg paths: String,
        autoMirror: Boolean = false,
        strokeWidth: Float = 1.8f,
    ): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        ).apply {
            paths.forEach { data ->
                addPath(
                    pathData = PathParser().parsePathString(data).toNodes(),
                    fill = null,
                    stroke = SolidColor(Color.Black), // Tinted by Icon(); the color here is ignored.
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
}
