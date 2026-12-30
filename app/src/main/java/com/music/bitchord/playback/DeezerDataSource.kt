package com.music.bitchord.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.music.bitchord.data.sources.direct.BlowfishCipher
import com.music.bitchord.data.sources.direct.DeezerDirectClient
import com.music.bitchord.data.sources.direct.DirectHttp
import okhttp3.Request
import okhttp3.Response
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

/**
 * Streams `bitchord-deezer://` URLs directly from Deezer's CDN and decrypts
 * every 3rd 2048-byte stripe on the fly using [BlowfishCipher], with aligned
 * HTTP Range support for seeking.
 */
class DeezerDataSource : BaseDataSource(/* isNetwork = */ true) {

    private var openedUri: Uri? = null
    private var response: Response? = null
    private var stream: InputStream? = null
    private var cipher: BlowfishCipher? = null

    private var stripeIndex = 0L
    private var totalBytes = -1L
    private var bytesRemaining = C.LENGTH_UNSET.toLong()
    private val stripeBuf = ByteArray(STRIPE_SIZE)
    private var stripeReadPos = 0
    private var stripeValidBytes = 0

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        require(uri.scheme == DeezerDirectClient.SCHEME) { "Unsupported scheme: ${uri.scheme}" }
        val cdnUrl = uri.getQueryParameter("u")?.takeIf { it.isNotBlank() }
            ?: throw IOException("Missing Deezer CDN URL")
        val trackId = uri.getQueryParameter("t")?.takeIf { it.isNotBlank() }
            ?: throw IOException("Missing Deezer track ID")

        val requestedPos = dataSpec.position.coerceAtLeast(0L)
        val alignedStart = (requestedPos / STRIPE_SIZE) * STRIPE_SIZE
        val skipInFirstStripe = (requestedPos - alignedStart).toInt()
        stripeIndex = alignedStart / STRIPE_SIZE
        stripeReadPos = 0
        stripeValidBytes = 0

        val reqBuilder = Request.Builder().url(cdnUrl)
        if (alignedStart > 0L) {
            reqBuilder.header("Range", "bytes=$alignedStart-")
        }
        val resp = DirectHttp.client.newCall(reqBuilder.build()).execute()
        if (!resp.isSuccessful) {
            resp.close()
            throw IOException("Deezer CDN HTTP ${resp.code}")
        }
        response = resp
        stream = resp.body?.byteStream() ?: run {
            resp.close()
            throw IOException("Empty Deezer CDN body")
        }

        val contentLength = resp.body?.contentLength() ?: -1L
        totalBytes = if (alignedStart > 0L && resp.code == 206 && contentLength > 0L) {
            alignedStart + contentLength
        } else {
            contentLength
        }

        cipher = BlowfishCipher(BlowfishCipher.deezerKey(trackId))
        openedUri = uri

        if (skipInFirstStripe > 0) {
            if (!fillNextStripe()) {
                close()
                throw EOFException("Unexpected EOF seeking Deezer stream")
            }
            if (skipInFirstStripe > stripeValidBytes) {
                close()
                throw EOFException("Seek past end of Deezer stream")
            }
            stripeReadPos = skipInFirstStripe
        }

        bytesRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            totalBytes > 0L -> (totalBytes - requestedPos).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }

        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        if (readLength == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        if (stripeReadPos >= stripeValidBytes) {
            if (!fillNextStripe()) {
                return C.RESULT_END_OF_INPUT
            }
        }

        val available = stripeValidBytes - stripeReadPos
        val toCopy = minOf(
            readLength.toLong(),
            available.toLong(),
            if (bytesRemaining == C.LENGTH_UNSET.toLong()) Long.MAX_VALUE else bytesRemaining,
        ).toInt()
        if (toCopy <= 0) return C.RESULT_END_OF_INPUT

        System.arraycopy(stripeBuf, stripeReadPos, buffer, offset, toCopy)
        stripeReadPos += toCopy
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= toCopy
        }
        bytesTransferred(toCopy)
        return toCopy
    }

    private fun fillNextStripe(): Boolean {
        val input = stream ?: return false
        var filled = 0
        while (filled < STRIPE_SIZE) {
            val n = input.read(stripeBuf, filled, STRIPE_SIZE - filled)
            if (n < 0) break
            filled += n
        }
        if (filled <= 0) return false
        if (filled == STRIPE_SIZE && (stripeIndex % 3L) == 0L) {
            cipher?.decryptCbcInPlace(stripeBuf, 0, STRIPE_SIZE, BlowfishCipher.DEEZER_IV)
        }
        stripeIndex++
        stripeReadPos = 0
        stripeValidBytes = filled
        return true
    }

    override fun getUri(): Uri? = openedUri

    override fun close() {
        openedUri = null
        runCatching { stream?.close() }
        runCatching { response?.close() }
        stream = null
        response = null
        cipher = null
        transferEnded()
    }

    class RoutingFactory(private val downstream: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource = RoutingDataSource(downstream.createDataSource())

        private class RoutingDataSource(private val inner: DataSource) : DataSource {
            private val deezer = DeezerDataSource()
            private var active: DataSource = inner

            override fun addTransferListener(transferListener: TransferListener) {
                inner.addTransferListener(transferListener)
                deezer.addTransferListener(transferListener)
            }

            override fun open(dataSpec: DataSpec): Long {
                active = if (dataSpec.uri.scheme == DeezerDirectClient.SCHEME) deezer else inner
                return active.open(dataSpec)
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                active.read(buffer, offset, length)

            override fun getUri(): Uri? = active.uri

            override fun getResponseHeaders(): Map<String, List<String>> = active.responseHeaders

            override fun close() {
                active.close()
            }
        }
    }

    companion object {
        private const val STRIPE_SIZE = 2048
    }
}
