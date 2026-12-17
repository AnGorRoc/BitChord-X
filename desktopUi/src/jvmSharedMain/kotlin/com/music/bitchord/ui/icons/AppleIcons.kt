package com.music.bitchord.ui.icons

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Dynamic artist icon colour (`--artist-icon` in BitChord-PC), provided while an Artist page is open.
 * Tints sidebar LogoMark, navigation icons, and settings gear while leaving text labels primary.
 */
val LocalArtistIconColor = compositionLocalOf<Color?> { null }

/**
 * Exact Apple Music / MusicKit vector glyphs from BitChord-PC (`NavIcons.tsx`, `Transport.tsx`, `LogoMark.tsx`).
 */
object AppleIcons {

    private fun svg24(name: String, vararg paths: String): ImageVector =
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
                    pathFillType = PathFillType.NonZero,
                    fill = SolidColor(Color.White),
                )
            }
        }.build()

    // Transport glyphs in BitChord-PC use viewBox="2 0 28 28"; we translate x by -2 into a 28x28 viewport.
    private fun svgTransport(name: String, mirrorX: Boolean = false, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 28.dp,
            defaultHeight = 28.dp,
            viewportWidth = 28f,
            viewportHeight = 28f,
        ).apply {
            if (mirrorX) {
                group(
                    scaleX = -1f,
                    scaleY = 1f,
                    pivotX = 16f,
                    pivotY = 14f,
                    translationX = -2f,
                ) {
                    paths.forEach { d ->
                        addPath(
                            pathData = addPathNodes(d),
                            pathFillType = PathFillType.NonZero,
                            fill = SolidColor(Color.White),
                        )
                    }
                }
            } else {
                group(translationX = -2f) {
                    paths.forEach { d ->
                        addPath(
                            pathData = addPathNodes(d),
                            pathFillType = PathFillType.NonZero,
                            fill = SolidColor(Color.White),
                        )
                    }
                }
            }
        }.build()

    private fun svgBox(name: String, vw: Float, vh: Float, defaultDp: Dp = 24.dp, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = defaultDp,
            defaultHeight = defaultDp,
            viewportWidth = vw,
            viewportHeight = vh,
        ).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    pathFillType = PathFillType.NonZero,
                    fill = SolidColor(Color.White),
                )
            }
        }.build()

    // ---- Brand Mark (logo-mark.svg, 730 x 484) -----------------------------

    val LogoMarkVector: ImageVector by lazy {
        ImageVector.Builder(
            name = "BitChordLogoMark",
            defaultWidth = 22.dp,
            defaultHeight = 14.6.dp,
            viewportWidth = 730f,
            viewportHeight = 484f,
        ).addPath(
            pathData = addPathNodes(
                "M6.73729 316.937C20.201 294.159 49.6986 286.649 72.4033 300.174H72.4277C237.603 398.282 510.121 407.302 667.823 359.439C693.147 351.759 719.927 366.055 727.602 391.378C735.276 416.715 720.992 443.477 695.649 451.176C514.618 506.132 213.674 495.514 23.5058 382.622C0.678772 369.103 -6.78757 339.685 6.73729 316.937ZM77.8135 154.865C89.38 136.046 113.982 130.11 132.77 141.676C270.528 226.369 480.519 250.891 643.46 201.43C664.592 195.047 686.911 206.957 693.324 228.052C699.689 249.184 687.774 271.46 666.679 277.886C480.555 334.36 249.169 307.004 90.9707 209.79C72.1827 198.224 66.247 173.628 77.8135 154.865ZM140.542 15.3012C149.722 0.246392 169.428 -4.52761 184.482 4.71335C304.811 78.2128 456.29 94.8593 634.684 54.101C651.874 50.1843 669.01 60.9551 672.927 78.1518C676.862 95.3486 666.134 112.484 648.9 116.401C453.677 161.021 286.219 141.799 151.129 59.2417C136.074 50.0006 131.301 30.3561 140.542 15.3012Z",
            ),
            fill = SolidColor(Color.White),
        ).build()
    }

    // ---- Sidebar Navigation Icons (NavIcons.tsx) ---------------------------

    val Search: ImageVector by lazy {
        svg24(
            "AppleSearch",
            "M17.979 18.553c.476 0 .813-.366.813-.835a.8.8 0 0 0-.235-.586l-3.45-3.457a5.6 5.6 0 0 0 1.158-3.413c0-3.098-2.535-5.633-5.633-5.633C7.542 4.63 5 7.156 5 10.262c0 3.098 2.534 5.632 5.632 5.632a5.6 5.6 0 0 0 3.274-1.055l3.472 3.472a.84.84 0 0 0 .6.242m-7.347-3.875c-2.417 0-4.416-2-4.416-4.416s2-4.417 4.416-4.417 4.417 2 4.417 4.417-2 4.416-4.417 4.416",
        )
    }

    val Home: ImageVector by lazy {
        svg24(
            "AppleHome",
            "M5.93 20.16a1.94 1.94 0 0 1-1.43-.502c-.334-.335-.502-.794-.502-1.393v-7.142c0-.362.062-.688.177-.953.123-.264.326-.529.6-.75l6.145-5.157c.176-.141.344-.247.52-.318q.263-.105.564-.105c.194 0 .388.035.565.105s.352.177.52.318l6.146 5.158c.273.23.467.476.59.75.124.264.177.59.177.96v7.134c0 .59-.159 1.058-.503 1.393q-.503.503-1.428.503zm12.14-1.172q.334 0 .547-.212a.69.69 0 0 0 .22-.511v-7.142c0-.177-.026-.344-.087-.459a1 1 0 0 0-.265-.353l-6.154-5.149a.8.8 0 0 0-.177-.115.4.4 0 0 0-.15-.035.4.4 0 0 0-.158.035l-.177.115-6.145 5.15a1 1 0 0 0-.274.352 1.1 1.1 0 0 0-.088.468v7.133c0 .203.08.379.23.511a.74.74 0 0 0 .546.212zm-8.323-4.7c0-.176.062-.326.177-.432a.6.6 0 0 1 .423-.159h3.315c.176 0 .326.053.432.16s.159.255.159.431v4.973H9.756v-4.973Z",
        )
    }

    val New: ImageVector by lazy {
        svg24(
            "AppleNew",
            "M9.92 11.354c.966 0 1.453-.487 1.453-1.49v-3.4c0-1.004-.487-1.483-1.453-1.483H6.452C5.487 4.981 5 5.46 5 6.464v3.4c0 1.003.487 1.49 1.452 1.49zm7.628 0c.965 0 1.452-.487 1.452-1.49v-3.4c0-1.004-.487-1.483-1.452-1.483h-3.46c-.974 0-1.46.479-1.46 1.483v3.4c0 1.003.486 1.49 1.46 1.49zm-7.65-1.073h-3.43q-.397.002-.396-.418v-3.4q-.002-.41.396-.41h3.43c.265 0 .402.137.402.41v3.4c0 .281-.137.418-.403.418m7.634 0h-3.43c-.273 0-.402-.137-.402-.418v-3.4c0-.273.129-.41.403-.41h3.43q.396 0 .395.41v3.4q.002.42-.396.418m-7.612 8.7c.966 0 1.453-.48 1.453-1.483v-3.407c0-.996-.487-1.483-1.453-1.483H6.452c-.965 0-1.452.487-1.452 1.483v3.407c0 1.004.487 1.483 1.452 1.483zm7.628 0c.965 0 1.452-.48 1.452-1.483v-3.407c0-.996-.487-1.483-1.452-1.483h-3.46c-.974 0-1.46.487-1.46 1.483v3.407c0 1.004.486 1.483 1.46 1.483zm-7.65-1.072h-3.43q-.397 0-.396-.41v-3.4c0-.282.13-.418.396-.418h3.43c.265 0 .402.136.402.418v3.4c0 .273-.137.41-.403.41m7.634 0h-3.43c-.273 0-.402-.137-.402-.41v-3.4c0-.282.129-.418.403-.418h3.43c.265 0 .395.136.395.418v3.4q.002.41-.396.41",
        )
    }

    val RecentlyAdded: ImageVector by lazy {
        svg24(
            "AppleRecentlyAdded",
            "M12 20c4.376 0 8-3.631 8-8 0-4.376-3.631-8-8.008-8C7.624 4 4 7.624 4 12c0 4.369 3.631 8 8 8m0-1.333A6.634 6.634 0 0 1 5.341 12a6.63 6.63 0 0 1 6.651-6.667A6.653 6.653 0 0 1 18.667 12 6.636 6.636 0 0 1 12 18.667m-.008-5.82a.54.54 0 0 0 .55-.549V7.012a.54.54 0 0 0-.55-.541.53.53 0 0 0-.541.54v4.746H7.898a.534.534 0 0 0-.549.541c0 .314.235.55.549.55h4.094z",
        )
    }

    val Artists: ImageVector by lazy {
        svg24(
            "AppleArtists",
            "M18.39 9.42c1.289-1.282 1.34-2.908.102-4.139-1.23-1.216-2.85-1.186-4.138.103zm-6.08 9.858a.66.66 0 0 0 .667-.667v-4.328l-.051-1.048 2.234-2.072c.842.11 1.728-.235 2.49-1.004l-4.03-4.035c-.776.761-1.098 1.633-.988 2.475l-6.805 7.332c-.278.3-.322.717.022 1.062L4.913 18.2a.31.31 0 0 0 .037.418l.212.22a.31.31 0 0 0 .425.029l1.208-.945c.33.344.755.3 1.048.022l3.8-3.516v4.182a.66.66 0 0 0 .667.667zm-5.053-2.073-.674-.674 6.453-6.84q.186.307.461.593.274.276.571.476z",
        )
    }

    val Albums: ImageVector by lazy {
        svg24(
            "AppleAlbums",
            "M15.477 3.937c-.044-.61-.396-.937-1.07-.937H9.431c-.675 0-1.027.327-1.07.937h7.115zm1.24 2.013c-.11-.654-.425-1.025-1.159-1.025H8.222c-.741 0-1.057.37-1.167 1.025zm-.3 14.05c1.313 0 2.083-.756 2.083-2.252v-8.37c0-1.496-.778-2.252-2.304-2.252H7.804Q5.502 7.124 5.5 9.38v8.369C5.5 19.244 6.27 20 7.804 20h8.612zm-.023-1.17H7.818c-.733 0-1.137-.392-1.137-1.148V9.437c0-.756.404-1.14 1.137-1.14h8.356c.727 0 1.145.384 1.145 1.14v8.245c0 .756-.418 1.148-.925 1.148",
        )
    }

    val Songs: ImageVector by lazy {
        svg24(
            "AppleSongs",
            "M9.732 19.241c1.077 0 2.688-.79 2.688-2.922V9.617c0-.388.074-.469.418-.542l3.347-.732a.48.48 0 0 0 .403-.484V5.105c0-.388-.315-.637-.689-.563l-3.764.82c-.47.102-.725.359-.725.769l.014 8.144c.037.36-.132.594-.454.66l-1.164.241c-1.465.308-2.154 1.055-2.154 2.16 0 1.122.864 1.905 2.08 1.905",
        )
    }

    val MusicVideos: ImageVector by lazy {
        svg24(
            "AppleMusicVideos",
            "M4.052 17.291h15.896c1.275 0 2.052-.788 2.052-2.061V6.052C22 4.779 21.223 4 19.948 4H4.052C2.777 4 2 4.779 2 6.052v9.178c0 1.273.777 2.061 2.052 2.061m.022-1.296c-.489 0-.787-.288-.787-.786V6.073c0-.49.298-.786.787-.786h15.852c.489 0 .787.296.787.786v9.136c0 .498-.298.786-.787.786zm3.906 3.999h8.04a.64.64 0 0 0 .645-.644.646.646 0 0 0-.645-.652H7.98a.646.646 0 0 0-.645.652.64.64 0 0 0 .645.644",
            "M14.405 9.188c.388-.098.505-.178.505-.646V6.971c0-.3-.107-.438-.536-.329l-2.337.578c-.398.099-.484.177-.484.647v3.604c0 .357-.031.425-.431.536l-.736.194c-.725.19-1.339.617-1.339 1.408 0 .677.515 1.172 1.318 1.172 1.143 0 1.92-.822 1.92-1.983v-2.747c0-.296.068-.375.238-.405z",
        )
    }

    val MadeForYou: ImageVector by lazy {
        svg24(
            "AppleMadeForYou",
            "M6.729 20.011H17.27c1.825 0 2.729-.903 2.729-2.694V6.706c0-1.79-.904-2.695-2.729-2.695H6.73C4.913 4.011 4 4.906 4 6.706v10.611c0 1.8.913 2.694 2.729 2.694m5.275-5.101c-3.085 0-5.31 1.486-6.24 3.372-.243-.235-.365-.574-.365-1.034V6.775c0-.904.478-1.365 1.347-1.365h10.508c.86 0 1.347.461 1.347 1.365v10.473c0 .451-.122.8-.356 1.025-.93-1.886-3.086-3.363-6.24-3.363zm0-1.452c1.66.018 2.964-1.399 2.964-3.259 0-1.747-1.304-3.19-2.964-3.19s-2.98 1.443-2.972 3.19c.009 1.86 1.312 3.233 2.972 3.26z",
        )
    }

    val Downloads: ImageVector by lazy {
        svg24(
            "AppleDownloads",
            "M12 20c4.376 0 8-3.631 8-8 0-4.376-3.631-8-8.008-8C7.624 4 4 7.624 4 12c0 4.369 3.631 8 8 8m0-1.333A6.634 6.634 0 0 1 5.341 12a6.63 6.63 0 0 1 6.651-6.667A6.653 6.653 0 0 1 18.667 12 6.636 6.636 0 0 1 12 18.667",
            "M12 7.5a.67.67 0 0 1 .667.667v5.48l1.647-1.647a.667.667 0 1 1 .943.943l-2.785 2.786a.667.667 0 0 1-.944 0l-2.785-2.786a.667.667 0 1 1 .943-.943l1.647 1.647v-5.48A.67.67 0 0 1 12 7.5",
        )
    }

    val AllPlaylists: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleAllPlaylists",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            group(scaleX = 0.92237f, scaleY = 0.92237f, translationX = 0.7f, translationY = 0.94f) {
                addPath(
                    pathData = addPathNodes(
                        "M5.55 8.73H7.4c.45 0 .8-.13 1.06-.38.25-.26.37-.62.37-1.1V5.5c0-.46-.12-.83-.37-1.08-.26-.26-.6-.39-1.06-.39H5.55c-.45 0-.8.13-1.06.39-.25.25-.37.62-.37 1.08v1.77c0 .47.12.83.37 1.09.26.25.6.38 1.06.38Zm.16-1.14c-.15 0-.26-.04-.34-.12-.07-.07-.1-.2-.1-.35V5.63c0-.15.03-.27.1-.35.08-.07.2-.11.34-.11h1.52c.14 0 .25.04.34.11.08.08.12.2.12.35v1.49c0 .16-.04.28-.12.35a.46.46 0 0 1-.34.12H5.7Zm5.62 1.14h1.84c.46 0 .8-.13 1.06-.38.25-.26.37-.62.37-1.1V5.5c0-.46-.12-.83-.37-1.08a1.4 1.4 0 0 0-1.06-.39h-1.84q-.675 0-1.05.39A1.5 1.5 0 0 0 9.9 5.5v1.77c0 .47.13.83.38 1.09.25.25.6.38 1.05.38Zm.16-1.14c-.15 0-.26-.04-.34-.12-.07-.07-.11-.2-.11-.35V5.63c0-.15.04-.27.11-.35.08-.07.19-.11.34-.11h1.53c.14 0 .25.04.33.11.08.08.11.2.11.35v1.49c0 .16-.04.28-.11.35-.08.08-.2.12-.33.12zm5.63 1.14h1.84c.45 0 .8-.13 1.06-.38.25-.26.38-.62.38-1.1V5.5c0-.46-.13-.83-.38-1.08-.25-.26-.6-.39-1.06-.39h-1.84q-.675 0-1.05.39c-.26.25-.38.62-.38 1.08v1.77c0 .47.12.83.38 1.09.25.25.6.38 1.05.38Zm.16-1.14c-.15 0-.26-.04-.34-.12-.08-.07-.12-.2-.12-.35V5.63c0-.15.04-.27.12-.35.08-.07.2-.11.34-.11h1.52c.14 0 .25.04.33.11.08.08.12.2.12.35v1.49c0 .16-.04.28-.12.35q-.105.12-.33.12zM5.55 14.35H7.4c.45 0 .8-.13 1.06-.38.25-.26.37-.62.37-1.08V11.1c0-.47-.12-.83-.37-1.09-.26-.25-.6-.38-1.06-.38H5.55c-.45 0-.8.13-1.06.38-.25.26-.37.62-.37 1.09v1.78c0 .46.12.82.37 1.08.26.25.6.38 1.06.38Zm.16-1.14c-.15 0-.26-.04-.34-.12-.07-.08-.1-.2-.1-.35v-1.5c0-.15.03-.26.1-.34.08-.08.2-.12.34-.12h1.52c.14 0 .25.04.34.12.08.08.12.2.12.34v1.5c0 .15-.04.27-.12.35a.45.45 0 0 1-.34.12H5.7Zm5.62 1.14h1.84c.46 0 .8-.13 1.06-.38.25-.26.37-.62.37-1.08V11.1c0-.47-.12-.83-.37-1.09a1.4 1.4 0 0 0-1.06-.38h-1.84c-.45 0-.8.13-1.05.38-.25.26-.38.62-.38 1.09v1.78c0 .46.13.82.38 1.08.25.25.6.38 1.05.38Zm.16-1.14c-.15 0-.26-.04-.34-.12a.52.52 0 0 1-.11-.35v-1.5c0-.15.04-.26.11-.34.08-.08.19-.12.34-.12h1.53q.21 0 .33.12c.08.08.11.2.11.34v1.5c0 .15-.04.27-.11.35-.08.08-.2.12-.33.12zm5.63 1.14h1.84c.45 0 .8-.13 1.06-.38.25-.26.38-.62.38-1.08V11.1c0-.47-.13-.83-.38-1.09-.25-.25-.6-.38-1.06-.38h-1.84c-.45 0-.8.13-1.05.38-.26.26-.38.62-.38 1.09v1.78c0 .46.12.82.38 1.08.25.25.6.38 1.05.38Zm.16-1.14c-.15 0-.26-.04-.34-.12s-.12-.2-.12-.35v-1.5c0-.15.04-.26.12-.34s.2-.12.34-.12h1.52q.21 0 .33.12c.08.08.12.2.12.34v1.5c0 .15-.04.27-.12.35q-.105.12-.33.12zM5.55 19.97H7.4c.45 0 .8-.13 1.06-.38.25-.26.37-.62.37-1.1v-1.76c0-.47-.12-.83-.37-1.09-.26-.25-.6-.38-1.06-.38H5.55c-.45 0-.8.13-1.06.38-.25.26-.37.62-.37 1.09v1.77c0 .47.12.83.37 1.09.26.25.6.38 1.06.38m.16-1.15c-.15 0-.26-.04-.34-.11-.07-.08-.1-.2-.1-.35v-1.49c0-.16.03-.28.1-.36.08-.07.2-.11.34-.11h1.52c.14 0 .25.04.34.11q.12.12.12.36v1.49c0 .15-.04.27-.12.35a.46.46 0 0 1-.34.11H5.7Zm5.62 1.15h1.84c.46 0 .8-.13 1.06-.38.25-.26.37-.62.37-1.1v-1.76c0-.47-.12-.83-.37-1.09a1.4 1.4 0 0 0-1.06-.38h-1.84c-.45 0-.8.13-1.05.38-.25.26-.38.62-.38 1.09v1.77c0 .47.13.83.38 1.09.25.25.6.38 1.05.38m.16-1.15c-.15 0-.26-.04-.34-.11a.52.52 0 0 1-.11-.35v-1.49c0-.16.04-.28.11-.36.08-.07.19-.11.34-.11h1.53c.14 0 .25.04.33.11.08.08.11.2.11.36v1.49c0 .15-.04.27-.11.35-.08.07-.2.11-.33.11zm5.63 1.15h1.84c.45 0 .8-.13 1.06-.38.25-.26.38-.62.38-1.1v-1.76c0-.47-.13-.83-.38-1.09-.25-.25-.6-.38-1.06-.38h-1.84c-.45 0-.8.13-1.05.38-.26.26-.38.62-.38 1.09v1.77c0 .47.12.83.38 1.09.25.25.6.38 1.05.38m.16-1.15c-.15 0-.26-.04-.34-.11-.08-.08-.12-.2-.12-.35v-1.49q0-.24.12-.36c.08-.07.2-.11.34-.11h1.52c.14 0 .25.04.33.11q.12.12.12.36v1.49c0 .15-.04.27-.12.35-.07.07-.18.11-.33.11z",
                    ),
                    fill = SolidColor(Color.White),
                )
            }
        }.build()
    }

    /** Lucide `ListMusic` (24x24, 1.8 stroke) used for individual playlist rows in BitChord-PC Sidebar. */
    val PlaylistRow: ImageVector by lazy {
        ImageVector.Builder(
            name = "ApplePlaylistRow",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            val strokeColor = SolidColor(Color.White)
            addPath(
                pathData = addPathNodes("M21 15V6M18.5 18a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5ZM12 12H3M16 6H3M12 18H3"),
                stroke = strokeColor,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    /** Lucide `Settings` gear (24x24, 1.9 stroke) used at the bottom-right of BitChord-PC Sidebar. */
    val SettingsGear: ImageVector by lazy {
        ImageVector.Builder(
            name = "AppleSettingsGear",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            val strokeColor = SolidColor(Color.White)
            addPath(
                pathData = addPathNodes(
                    "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
                ),
                stroke = strokeColor,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData = addPathNodes("M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z"),
                stroke = strokeColor,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }

    // ---- Transport & Chrome Icons (Transport.tsx) --------------------------

    val Play: ImageVector by lazy {
        svgTransport(
            "ApplePlay",
            false,
            "M10.345 23.287c.415 0 .763-.15 1.22-.407l12.742-7.404c.838-.481 1.178-.855 1.178-1.46 0-.599-.34-.972-1.178-1.462L11.565 5.158c-.457-.265-.805-.407-1.22-.407-.789 0-1.345.606-1.345 1.57V21.71c0 .971.556 1.577 1.345 1.577z",
        )
    }

    val Pause: ImageVector by lazy {
        svgTransport(
            "ApplePause",
            false,
            "M13.293 22.772c.955 0 1.436-.481 1.436-1.436V6.677c0-.98-.481-1.427-1.436-1.427h-2.457c-.954 0-1.436.473-1.436 1.427v14.66c-.008.954.473 1.435 1.436 1.435h2.457zm7.87 0c.954 0 1.427-.481 1.427-1.436V6.677c0-.98-.473-1.427-1.428-1.427h-2.465c-.955 0-1.428.473-1.428 1.427v14.66c0 .954.473 1.435 1.428 1.435h2.465z",
        )
    }

    val Forward: ImageVector by lazy {
        svgTransport(
            "AppleForward",
            false,
            "M18.14 20.68c.365 0 .672-.107 1.038-.323l8.508-4.997c.623-.365.938-.814.938-1.37 0-.564-.307-.988-.938-1.361l-8.508-4.997c-.366-.216-.68-.324-1.046-.324-.73 0-1.337.556-1.337 1.569v4.773c-.108-.399-.406-.73-.904-1.021L7.382 7.632c-.357-.216-.672-.324-1.037-.324-.73 0-1.345.556-1.345 1.569v10.235c0 1.013.614 1.569 1.345 1.569.365 0 .68-.108 1.037-.324l8.509-4.997c.49-.29.796-.631.904-1.038v4.79c0 1.013.615 1.569 1.345 1.569z",
        )
    }

    val Backward: ImageVector by lazy {
        svgTransport(
            "AppleBackward",
            true,
            "M18.14 20.68c.365 0 .672-.107 1.038-.323l8.508-4.997c.623-.365.938-.814.938-1.37 0-.564-.307-.988-.938-1.361l-8.508-4.997c-.366-.216-.68-.324-1.046-.324-.73 0-1.337.556-1.337 1.569v4.773c-.108-.399-.406-.73-.904-1.021L7.382 7.632c-.357-.216-.672-.324-1.037-.324-.73 0-1.345.556-1.345 1.569v10.235c0 1.013.614 1.569 1.345 1.569.365 0 .68-.108 1.037-.324l8.509-4.997c.49-.29.796-.631.904-1.038v4.79c0 1.013.615 1.569 1.345 1.569z",
        )
    }

    val Shuffle: ImageVector by lazy {
        svgTransport(
            "AppleShuffle",
            false,
            "M20.767 20.44a.81.81 0 00.49-.183l2.58-2.174c.316-.266.316-.681 0-.955l-2.58-2.183a.81.81 0 00-.49-.183c-.415 0-.673.258-.673.673v1.245h-1.162c-.739 0-1.195-.233-1.718-.847l-1.527-1.801 1.527-1.81c.54-.63.946-.847 1.677-.847h1.203v1.279c0 .407.258.664.673.664a.801.801 0 00.49-.174l2.58-2.175c.316-.266.316-.69 0-.955l-2.58-2.183a.761.761 0 00-.49-.183c-.415 0-.673.258-.673.665v1.386h-1.212c-1.228 0-1.992.34-2.863 1.386l-1.412 1.668-1.469-1.751c-.805-.946-1.569-1.303-2.747-1.303H8.896c-.53 0-.896.348-.896.838s.365.838.896.838h1.437c.697 0 1.162.225 1.685.847l1.519 1.801-1.52 1.81c-.53.623-.954.847-1.643.847H8.896c-.53 0-.896.348-.896.838s.365.838.896.838h1.536c1.179 0 1.901-.356 2.706-1.303l1.478-1.751 1.444 1.718c.822.98 1.627 1.336 2.822 1.336h1.212v1.412c0 .415.258.672.673.672z",
        )
    }

    val Repeat: ImageVector by lazy {
        svgTransport(
            "AppleRepeat",
            false,
            "M9.545 14.272a.856.856 0 00.863-.855v-.448c0-1.004.706-1.677 1.785-1.677h5.005v1.362c0 .407.258.664.673.664a.745.745 0 00.49-.183l2.581-2.166c.316-.266.316-.69 0-.955l-2.581-2.183a.745.745 0 00-.49-.183c-.415 0-.672.258-.672.665v1.294h-4.881c-2.217 0-3.628 1.254-3.628 3.213v.597c0 .474.382.855.855.855zm4.864 5.952c.407 0 .664-.257.664-.664v-1.303h4.881c2.225 0 3.628-1.254 3.628-3.213v-.597a.854.854 0 10-1.71 0v.448c0 1.004-.714 1.677-1.793 1.677h-5.006v-1.353c0-.407-.257-.664-.664-.664a.767.767 0 00-.498.182l-2.573 2.175c-.324.257-.315.68 0 .946l2.573 2.192a.807.807 0 00.498.174z",
        )
    }

    val RepeatOne: ImageVector by lazy {
        svgTransport(
            "AppleRepeatOne",
            false,
            "M9.545 14.273a.84.84 0 00.863-.856v-.448c0-1.004.706-1.677 1.785-1.677h3.403v1.362c0 .407.258.664.673.664a.745.745 0 00.49-.183l2.581-2.166c.316-.266.316-.69 0-.955L16.76 7.831a.745.745 0 00-.49-.183c-.415 0-.673.258-.673.665v1.294h-3.278c-2.217 0-3.628 1.254-3.628 3.213v.597c0 .49.374.855.855.855zm4.864 5.951c.407 0 .664-.257.664-.664v-1.303h4.881c2.225 0 3.628-1.254 3.628-3.213v-.597a.838.838 0 00-.855-.855.833.833 0 00-.855.855v.448c0 1.004-.714 1.677-1.793 1.677h-5.006v-1.353c0-.407-.257-.664-.664-.664a.767.767 0 00-.498.182l-2.573 2.175c-.324.257-.315.68 0 .946l2.573 2.192a.807.807 0 00.498.174z",
            "M22.752 12.313c.473 0 .747-.257.747-.771V8.503c0-.54-.357-.904-.888-.904-.44 0-.698.14-1.038.398l-.838.656c-.2.15-.266.299-.266.473 0 .257.19.465.498.465.133 0 .24-.042.349-.125l.614-.514h.058v2.59c0 .514.274.771.764.771z",
        )
    }

    val UpNext: ImageVector by lazy {
        svgBox(
            "AppleUpNext",
            18f,
            18f,
            18.dp,
            "M2.634 5.537a.906.906 0 1 0 0-1.813.906.906 0 1 0 0 1.813m3.192-.325h9.865a.576.576 0 0 0 .585-.578.58.58 0 0 0-.585-.585H5.826a.574.574 0 0 0-.585.585c0 .325.253.578.585.578M2.634 9.906c.506 0 .91-.404.91-.91a.906.906 0 0 0-.91-.91.906.906 0 0 0-.91.91c0 .506.405.91.91.91m3.192-.325h9.865a.582.582 0 1 0 0-1.162H5.826a.57.57 0 0 0-.585.577c0 .325.253.585.585.585m-3.192 4.694a.91.91 0 1 0-.001-1.82.91.91 0 0 0 0 1.82zm3.192-.332h9.865a.576.576 0 0 0 .585-.577.58.58 0 0 0-.585-.585H5.826a.574.574 0 0 0-.585.585c0 .324.253.577.585.577",
        )
    }

    val Lyrics: ImageVector by lazy {
        svgBox(
            "AppleLyrics",
            64f,
            64f,
            18.dp,
            "M18.53 62.724c1.764 0 3.115-.81 5.257-2.707l9.816-8.638h16.62c8.72 0 13.777-5.152 13.777-13.777V15.053c0-8.625-5.056-13.777-13.777-13.777H13.777C5.057 1.276 0 6.42 0 15.053v22.549c0 8.633 5.27 13.777 13.456 13.777h1.016v6.793c0 2.812 1.511 4.552 4.057 4.552zm1.57-7.16v-8.11c0-1.81-.805-2.485-2.486-2.485h-3.55c-5.165 0-7.654-2.603-7.654-7.654V15.34c0-5.033 2.489-7.632 7.654-7.632h35.872c5.149 0 7.654 2.599 7.654 7.632v21.975c0 5.051-2.505 7.654-7.654 7.654H33.188c-1.835 0-2.702.33-4.012 1.65zm-2.212-32.177c0 3.398 2.156 5.936 5.388 5.936 1.361 0 2.592-.302 3.372-1.263h.385c-.868 2.231-3 3.845-5.303 4.4-.95.243-1.327.737-1.327 1.425 0 .8.658 1.36 1.51 1.36 3.174 0 8.8-3.775 8.8-10.6 0-4.138-2.602-7.336-6.588-7.336-3.576 0-6.237 2.518-6.237 6.078m15.663 0c0 3.398 2.134 5.936 5.387 5.936 1.34 0 2.593-.302 3.373-1.263h.39c-.865 2.231-3.023 3.845-5.308 4.4-.947.243-1.327.737-1.327 1.425 0 .8.636 1.36 1.51 1.36 3.178 0 8.779-3.775 8.779-10.6 0-4.138-2.577-7.336-6.567-7.336-3.577 0-6.237 2.518-6.237 6.078",
        )
    }

    val LyricsActive: ImageVector by lazy {
        svgBox(
            "AppleLyricsActive",
            64f,
            64f,
            18.dp,
            "M17.347 62.821c1.254 0 2.21-.572 3.705-1.933L31.78 51.26h18.443C58.943 51.26 64 46.13 64 37.504V14.956C64 6.33 58.944 1.179 50.223 1.179H13.777C5.057 1.179 0 6.322 0 14.956v22.548C0 46.137 5.27 51.26 13.456 51.26h.994v8.327c0 1.97 1.095 3.235 2.897 3.235zm-.108-39.64c0-3.71 2.79-6.37 6.53-6.37 4.18 0 6.89 3.383 6.89 7.694 0 7.102-5.871 11.086-9.19 11.086-.917 0-1.596-.593-1.596-1.43 0-.742.387-1.242 1.403-1.474 2.4-.587 4.629-2.31 5.53-4.606h-.407c-.823.983-2.108 1.318-3.512 1.318-3.417 0-5.648-2.669-5.648-6.217zm16.387 0c0-3.71 2.77-6.37 6.508-6.37 4.18 0 6.912 3.383 6.912 7.694 0 7.102-5.871 11.086-9.179 11.086-.928 0-1.617-.593-1.617-1.43 0-.742.39-1.242 1.392-1.474 2.436-.587 4.654-2.31 5.551-4.606h-.407c-.823.983-2.108 1.318-3.523 1.318-3.405 0-5.637-2.669-5.637-6.217z",
        )
    }

    val Star: ImageVector by lazy {
        svgBox(
            "AppleStar",
            64f,
            64f,
            18.dp,
            "M13.559 60.051c1.102.86 2.5.565 4.166-.645l14.218-10.455L46.19 59.406c1.666 1.21 3.037 1.505 4.166.645 1.102-.833 1.344-2.204.672-4.166l-5.618-16.718 14.353-10.32c1.666-1.183 2.338-2.42 1.908-3.764-.43-1.29-1.693-1.935-3.763-1.908l-17.605.108-5.348-16.8C34.308 4.496 33.34 3.5 31.944 3.5c-1.372 0-2.34.995-2.984 2.984L23.61 23.283l-17.605-.108c-2.07-.027-3.333.618-3.763 1.908-.457 1.344.242 2.58 1.909 3.763l14.352 10.321-5.617 16.718c-.672 1.962-.43 3.333.672 4.166Zm3.87-5.321c-.054-.054-.027-.081 0-.242l5.349-15.374c.376-1.049.161-1.882-.78-2.527L8.613 27.341c-.134-.08-.161-.134-.134-.215.027-.08.08-.08.242-.08l16.26.295c1.103.027 1.802-.43 2.151-1.532l4.677-15.562c.027-.162.08-.215.134-.215.08 0 .135.053.162.215l4.676 15.562c.35 1.102 1.048 1.559 2.15 1.532l16.261-.296c.162 0 .216 0 .243.081.027.08-.027.134-.135.215l-13.385 9.246c-.94.645-1.156 1.478-.78 2.527l5.35 15.374c.026.161.053.188 0 .242-.055.08-.135.026-.243-.054l-12.928-9.864c-.86-.672-1.855-.672-2.715 0l-12.928 9.864c-.107.08-.188.134-.242.054Z",
        )
    }

    val StarFilled: ImageVector by lazy {
        svgBox(
            "AppleStarFilled",
            64f,
            64f,
            18.dp,
            "M13.559 60.051c1.102.86 2.5.565 4.166-.645l14.218-10.455L46.19 59.406c1.666 1.21 3.037 1.505 4.166.645 1.102-.833 1.344-2.204.672-4.166l-5.618-16.718 14.353-10.32c1.666-1.183 2.338-2.42 1.908-3.764-.43-1.29-1.693-1.935-3.763-1.908l-17.605.108-5.348-16.8C34.308 4.496 33.34 3.5 31.944 3.5c-1.372 0-2.34.995-2.984 2.984L23.61 23.283l-17.605-.108c-2.07-.027-3.333.618-3.763 1.908-.457 1.344.242 2.58 1.909 3.763l14.352 10.321-5.617 16.718c-.672 1.962-.43 3.333.672 4.166Z",
        )
    }

    /** Four-colour Google "G" mark (`AccountButton.tsx`). Render with `tint = Color.Unspecified`. */
    val GoogleG: ImageVector by lazy {
        ImageVector.Builder(
            name = "GoogleG",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 48f,
            viewportHeight = 48f,
        ).apply {
            addPath(
                pathData = addPathNodes("M24,9.5c3.54,0 6.71,1.22 9.21,3.6l6.85,-6.85C35.9,2.38 30.47,0 24,0 14.62,0 6.51,5.38 2.56,13.22l7.98,6.19C12.43,13.72 17.74,9.5 24,9.5z"),
                fill = SolidColor(Color(0xFFEA4335)),
            )
            addPath(
                pathData = addPathNodes("M46.98,24.55c0,-1.57 -0.15,-3.09 -0.38,-4.55H24v9.02h12.94c-0.58,2.96 -2.26,5.48 -4.78,7.18l7.73,6c4.51,-4.18 7.09,-10.36 7.09,-17.65z"),
                fill = SolidColor(Color(0xFF4285F4)),
            )
            addPath(
                pathData = addPathNodes("M10.53,28.59c-0.48,-1.45 -0.76,-2.99 -0.76,-4.59s0.27,-3.14 0.76,-4.59l-7.98,-6.19C0.92,16.46 0,20.12 0,24c0,3.88 0.92,7.54 2.56,10.78l7.97,-6.19z"),
                fill = SolidColor(Color(0xFFFBBC05)),
            )
            addPath(
                pathData = addPathNodes("M24,48c6.48,0 11.93,-2.13 15.89,-5.81l-7.73,-6c-2.15,1.45 -4.92,2.3 -8.16,2.3 -6.26,0 -11.57,-4.22 -13.47,-9.91l-7.98,6.19C6.51,42.62 14.62,48 24,48z"),
                fill = SolidColor(Color(0xFF34A853)),
            )
        }.build()
    }
}

/**
 * Monochrome BitChord wave glyph (`LogoMark.tsx`), sized by width (`width * 484 / 730` height),
 * automatically adopting [LocalArtistIconColor] when on an artist page.
 */
@Composable
fun BitChordLogoMark(
    width: Dp = 22.dp,
    tint: Color = LocalArtistIconColor.current ?: LocalContentColor.current,
    modifier: Modifier = Modifier,
) {
    val height = width * (484f / 730f)
    Icon(
        imageVector = AppleIcons.LogoMarkVector,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(width = width, height = height),
    )
}

/**
 * BitChord-PC's sidebar wordmark (`Sidebar.tsx` lines 265-268):
 * `[LogoMark 22px]` + `8px gap` + `"BitChord"` (`700 19px/24px`, `-0.01em` tracking).
 */
@Composable
fun BitChordWordmark(
    wordColor: Color = LocalContentColor.current,
    markColor: Color = LocalArtistIconColor.current ?: wordColor,
    markWidth: Dp = 22.dp,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        BitChordLogoMark(width = markWidth, tint = markColor)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "BitChord",
            color = wordColor,
            fontSize = 19.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.19).sp,
            maxLines = 1,
        )
    }
}

/**
 * Play <-> Pause cross-blur scale morph (`PlayPauseIcon` in `Transport.tsx`).
 */
@Composable
fun ApplePlayPauseMorphIcon(
    playing: Boolean,
    size: Dp = 28.dp,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    val playAlpha by animateFloatAsState(
        targetValue = if (playing) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 340f),
        label = "playAlpha",
    )
    val playScale by animateFloatAsState(
        targetValue = if (playing) 0.5f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 340f),
        label = "playScale",
    )
    val playBlur by animateDpAsState(
        targetValue = if (playing) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 340f),
        label = "playBlur",
    )
    val pauseAlpha = 1f - playAlpha
    val pauseScale = 1.5f - playScale
    val pauseBlur by animateDpAsState(
        targetValue = if (playing) 0.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 340f),
        label = "pauseBlur",
    )

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (playAlpha > 0.01f) {
            Icon(
                imageVector = AppleIcons.Play,
                contentDescription = if (!playing) contentDescription else null,
                tint = tint,
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        alpha = playAlpha
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .then(if (playBlur > 0.dp) Modifier.blur(playBlur) else Modifier),
            )
        }
        if (pauseAlpha > 0.01f) {
            Icon(
                imageVector = AppleIcons.Pause,
                contentDescription = if (playing) contentDescription else null,
                tint = tint,
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        alpha = pauseAlpha
                        scaleX = pauseScale
                        scaleY = pauseScale
                    }
                    .then(if (pauseBlur > 0.dp) Modifier.blur(pauseBlur) else Modifier),
            )
        }
    }
}

/**
 * Minimal concentric speaker icon (`VolumeIcon` in `Transport.tsx`):
 * softly tinted cone with two radial arcs (dimming outer arc below 50%, crisp `×` when muted).
 */
@Composable
fun AppleVolumeIcon(
    level: Float,
    size: Dp = 18.dp,
    tint: Color = LocalContentColor.current,
) {
    val muted = level <= 0.001f
    val high = level >= 0.5f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = speakerConeVector,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size),
        )
        Canvas(Modifier.size(size)) {
            val scale = this.size.width / 24f
            val stroke = Stroke(width = 1.75f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (muted) {
                drawLine(
                    color = tint,
                    start = Offset(15.75f * scale, 10.25f * scale),
                    end = Offset(19.25f * scale, 13.75f * scale),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = Offset(19.25f * scale, 10.25f * scale),
                    end = Offset(15.75f * scale, 13.75f * scale),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            } else {
                drawArc(
                    color = tint,
                    startAngle = -42f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset((12f - 4.25f) * scale, (12f - 4.25f) * scale),
                    size = Size(8.5f * scale, 8.5f * scale),
                    style = stroke,
                )
                drawArc(
                    color = tint.copy(alpha = if (high) tint.alpha else tint.alpha * 0.25f),
                    startAngle = -45f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset((11.5f - 7.75f) * scale, (12f - 7.75f) * scale),
                    size = Size(15.5f * scale, 15.5f * scale),
                    style = stroke,
                )
            }
        }
    }
}

private val speakerConeVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppleSpeakerCone",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        val path = addPathNodes("M11.15 6.45 7.25 9.5H5.1A1.35 1.35 0 0 0 3.75 10.85v2.3A1.35 1.35 0 0 0 5.1 14.5h2.15l3.9 3.05a.55.55 0 0 0 .9-.43V6.88a.55.55 0 0 0-.9-.43Z")
        addPath(
            pathData = path,
            fill = SolidColor(Color.White),
            fillAlpha = 0.14f,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}
