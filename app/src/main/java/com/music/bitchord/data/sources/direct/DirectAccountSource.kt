package com.music.bitchord.data.sources.direct

import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.MusicSource
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceHealth
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamRequest
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [MusicSource] that connects directly to Deezer, Qobuz, or Tidal using the
 * user's own account credentials stored in [DirectAccountSecrets], without
 * any external or local HTTP bridge server.
 */
class DirectAccountSource(
    override val config: SourceConfig,
) : MusicSource, SourceRegistry.ConfigBacked {

    override val configId: String get() = config.id
    override val kind: SourceKind get() = config.kind
    override val displayName: String
        get() = config.label.ifBlank {
            DirectProviderType.fromId(config.accountProvider)?.displayName ?: kind.label
        }

    private val provider: DirectProviderType? = DirectProviderType.fromId(config.accountProvider)

    private val deezer by lazy { DeezerDirectClient() }
    private val qobuz by lazy { QobuzDirectClient() }
    private val tidal by lazy { TidalDirectClient() }

    override suspend fun health(): SourceHealth = withContext(Dispatchers.IO) {
        val type = provider ?: return@withContext SourceHealth.Rejected("Unknown provider")
        val secret = DirectAccountSecrets.get(config.id)
            ?: return@withContext SourceHealth.Rejected("Not signed in")
        val result = when (type) {
            DirectProviderType.DEEZER -> deezer.verifyArl(secret)
            DirectProviderType.QOBUZ -> qobuz.verifyToken(secret)
            DirectProviderType.TIDAL -> tidal.verifyRefreshToken(secret)
        }
        result.fold(
            onSuccess = { info ->
                val detail = listOfNotNull(info.displayName, info.plan)
                    .distinct()
                    .joinToString(" · ")
                    .ifBlank { type.displayName }
                SourceHealth.Ok(detail)
            },
            onFailure = { err ->
                val msg = err.message ?: "Auth failed"
                if (msg.contains("HTTP 5", ignoreCase = true) || msg.contains("timeout", ignoreCase = true)) {
                    SourceHealth.Unreachable(msg)
                } else {
                    SourceHealth.Rejected(msg)
                }
            },
        )
    }

    override suspend fun search(
        query: String,
        limit: Int,
        waitForAll: Boolean,
        request: StreamRequest?,
        target: TrackMatcher.Target?,
    ): List<Song> = withContext(Dispatchers.IO) {
        val type = provider ?: return@withContext emptyList()
        val secret = DirectAccountSecrets.get(config.id) ?: return@withContext emptyList()
        val q = buildString {
            if (target != null && target.title.isNotBlank()) {
                append(target.title)
                if (target.artist.isNotBlank()) append(" ").append(target.artist)
            } else {
                append(query)
            }
        }.trim()
        if (q.isEmpty()) return@withContext emptyList()
        runCatching {
            when (type) {
                DirectProviderType.DEEZER -> deezer.search(config.id, q, secret, limit)
                DirectProviderType.QOBUZ -> qobuz.search(config.id, q, secret, limit)
                DirectProviderType.TIDAL -> tidal.search(config.id, q, secret, limit)
            }
        }.getOrElse { err ->
            TrackLog.w(TAG, "$displayName search failed: ${err.message}")
            emptyList()
        }
    }

    override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? =
        withContext(Dispatchers.IO) {
            val type = provider ?: return@withContext null
            val secret = DirectAccountSecrets.get(config.id) ?: return@withContext null
            val picked = SourceRegistry.config(config.id)?.pickedQuality ?: config.pickedQuality
            runCatching {
                when (type) {
                    DirectProviderType.DEEZER -> deezer.resolveStream(trackId, secret, picked, request)
                    DirectProviderType.QOBUZ -> qobuz.resolveStream(trackId, secret, picked, request)
                    DirectProviderType.TIDAL -> tidal.resolveStream(trackId, secret, picked, request)
                }
            }.getOrElse { err ->
                TrackLog.w(TAG, "$displayName stream failed: ${err.message}")
                null
            }
        }

    companion object {
        private const val TAG = "BitChord"
    }
}
