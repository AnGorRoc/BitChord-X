package com.music.bitchord.playback.smart

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AutomixModelStoreTest {

    @Test
    fun `cancel resets Downloading to Idle and allows restarting`() {
        val dir = Files.createTempDirectory("automix-model-store-test").toFile()
        val executor = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val store = AutomixModelStore(scope)
            store.attach(dir)
            assertEquals(AutomixModelState.Idle, store.state.value)

            store.ensureDownloaded()
            assertIs<AutomixModelState.Downloading>(store.state.value)

            store.cancel()
            assertEquals(AutomixModelState.Idle, store.state.value)

            store.ensureDownloaded()
            assertIs<AutomixModelState.Downloading>(store.state.value)

            store.cancel()
            assertEquals(AutomixModelState.Idle, store.state.value)
        } finally {
            scope.cancel()
            dispatcher.close()
            executor.shutdownNow()
            dir.deleteRecursively()
        }
    }
}
