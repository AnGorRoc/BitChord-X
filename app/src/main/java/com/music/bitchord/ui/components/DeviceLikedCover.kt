package com.music.bitchord.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.music.bitchord.R

/**
 * The cover of the Liked songs kept on this device while there is no account:
 * the very image YouTube Music gives its own Liked Music, with a phone drawn
 * over its lower-right corner to say these likes live on the device. The
 * phone is part of the picture, so it keeps its proportion at any size.
 */
@Composable
fun DeviceLikedCover(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.liked_on_device),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}
