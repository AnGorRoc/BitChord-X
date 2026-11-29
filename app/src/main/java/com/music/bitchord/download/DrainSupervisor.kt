package com.music.bitchord.download

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Decides how long [DownloadService] lives: when the drain starts, when it is
 * allowed to stop, and what happens to a track that arrives while it is
 * stopping.
 */
internal class DrainSupervisor(
    private val scope: CoroutineScope,
    /** Whether the queue still holds a track that was not fetched. */
    private val hasWork: () -> Boolean,
    /** One full pass of the workers over the queue; returns when it is empty. */
    private val drainPass: suspend () -> Unit,
    /** Keeps the notification current; cancelled with the pass it belongs to. */
    private val reporter: suspend () -> Unit,
    /** `stopSelfResult(startId)` in production; true when it is really stopping. */
    private val stopService: (startId: Int) -> Boolean,
    /** Remove the foreground notification — never stop the service. */
    private val clearNotification: () -> Unit,
) {

    private var drainJob: Job? = null
    private var reporterJob: Job? = null
    private var latestStartId = 0

    val running: Boolean get() = drainJob?.isActive == true
    val reporting: Boolean get() = reporterJob?.isActive == true
    val startId: Int get() = latestStartId

    fun onStartCommand(startId: Int, drain: Boolean = true) {
        latestStartId = startId
        if (!drain || running) return
        begin()
    }

    private fun begin() {
        reporterJob?.cancel()
        reporterJob = scope.launch { reporter() }
        drainJob = scope.launch {
            drainPass()
            finish()
        }
    }

    private fun finish() {
        drainJob = null
        if (hasWork()) {
            begin()
            return
        }
        reporterJob?.cancel()
        reporterJob = null
        clearNotification()
        if (!stopService(latestStartId)) begin()
    }

    fun cancelAll() {
        drainJob?.cancel()
        drainJob = null
        reporterJob?.cancel()
        reporterJob = null
        clearNotification()
        stopService(latestStartId)
    }
}
