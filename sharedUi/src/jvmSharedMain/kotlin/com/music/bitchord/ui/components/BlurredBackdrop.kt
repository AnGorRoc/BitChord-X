package com.music.bitchord.ui.components

import androidx.compose.runtime.Composable

/**
 * What to load for a release card's backdrop: the lower part of the cover at
 * [url], blurred the way Apple Music blurs it under a release, as an image
 * model for `AsyncImage`.
 *
 * The blur is done once, on a bitmap a few dozen pixels across, when the
 * image loads — never per frame — and the image cache keeps the result, so a
 * card scrolling past costs one draw of a finished picture. Null until the
 * blur is ready: never the cover itself, which stretched into the strip read
 * as the cover twice.
 */
@Composable
expect fun rememberBlurredBackdrop(url: String?): Any?
