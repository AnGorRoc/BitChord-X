package com.music.bitchord.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The exact `lucide-react` strokes BitChord-PC draws its chrome with (`ChevronDown`, `Maximize`,
 * `Minimize`, `Maximize2`, `MoreHorizontal`, `Smartphone`), 24x24 viewBox, round caps and joins.
 */
object LucideIcons {

    private fun stroke(name: String, width: Float, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val ChevronDown: ImageVector by lazy { stroke("ChevronDown", 2f, "M6 9l6 6 6-6") }

    val Maximize: ImageVector by lazy {
        stroke(
            "Maximize", 2f,
            "M8 3H5a2 2 0 0 0-2 2v3",
            "M21 8V5a2 2 0 0 0-2-2h-3",
            "M3 16v3a2 2 0 0 0 2 2h3",
            "M16 21h3a2 2 0 0 0 2-2v-3",
        )
    }

    val Minimize: ImageVector by lazy {
        stroke(
            "Minimize", 2f,
            "M8 3v3a2 2 0 0 1-2 2H3",
            "M21 8h-3a2 2 0 0 1-2-2V3",
            "M3 16h3a2 2 0 0 1 2 2v3",
            "M16 21v-3a2 2 0 0 1 2-2h3",
        )
    }

    val Maximize2: ImageVector by lazy {
        stroke("Maximize2", 2.25f, "M15 3h6v6", "M9 21H3v-6", "M21 3l-7 7", "M3 21l7-7")
    }

    val MoreHorizontal: ImageVector by lazy {
        stroke(
            "MoreHorizontal", 2f,
            "M13 12a1 1 0 1 1-2 0 1 1 0 0 1 2 0z",
            "M20 12a1 1 0 1 1-2 0 1 1 0 0 1 2 0z",
            "M6 12a1 1 0 1 1-2 0 1 1 0 0 1 2 0z",
        )
    }

    val Smartphone: ImageVector by lazy {
        stroke(
            "Smartphone", 1.75f,
            "M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z",
            "M12 18h.01",
        )
    }

    // ---- BitChord-PC tray popup (tray.html) ---------------------------------

    val TrayChevronRight: ImageVector by lazy { stroke("TrayChevronRight", 2f, "m9 18 6-6-6-6") }

    val TrayPlaylistAdd: ImageVector by lazy {
        stroke("TrayPlaylistAdd", 1.85f, "M4.25 6.5h12.5", "M4.25 11.5h12.5", "M4.25 16.5h7.25", "M17 14v5.5", "M14.25 16.75h5.5")
    }

    val TrayRadio: ImageVector by lazy {
        ImageVector.Builder("TrayRadio", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(pathData = addPathNodes("M10.6 12a1.4 1.4 0 1 0 2.8 0a1.4 1.4 0 1 0-2.8 0Z"), fill = SolidColor(Color.White))
            listOf(
                "M8.75 8.75a4.6 4.6 0 0 0 0 6.5",
                "M15.25 8.75a4.6 4.6 0 0 1 0 6.5",
                "M6.1 6.1a8.35 8.35 0 0 0 0 11.8",
                "M17.9 6.1a8.35 8.35 0 0 1 0 11.8",
            ).forEach { d ->
                addPath(
                    pathData = addPathNodes(d), stroke = SolidColor(Color.White), strokeLineWidth = 1.85f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }

    val TrayVolume: ImageVector by lazy {
        stroke("TrayVolume", 2f, "M11 5 6 9H2v6h4l5 4V5Z", "M15.54 8.46a5 5 0 0 1 0 7.07", "M19.07 4.93a10 10 0 0 1 0 14.14")
    }

    val TrayMuted: ImageVector by lazy {
        stroke("TrayMuted", 2f, "M11 5 6 9H2v6h4l5 4V5Z", "M22 9l-6 6", "M16 9l6 6")
    }

    val TrayOpen: ImageVector by lazy {
        stroke("TrayOpen", 2f, "M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3Z", "m9 14 6-6", "M10 8h5v5")
    }

    val TrayMinimize: ImageVector by lazy {
        stroke("TrayMinimize", 2f, "M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3Z", "M8 14h8", "m12 8v4", "m9.5 10.5 2.5 2 2.5-2")
    }

    val TrayPower: ImageVector by lazy {
        stroke("TrayPower", 2f, "M12 2v10", "M18.4 6.6a9 9 0 1 1-12.77.04")
    }
}

