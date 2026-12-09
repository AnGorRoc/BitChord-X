package com.music.bitchord.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Time to first frame, cold, under three compilation states:
 *
 *  - [startupNoCompilation]: nothing compiled ahead of time — the floor, what a
 *    fresh install runs until the JIT has caught up.
 *  - [startupWithProfile]: only what `baseline-prof.txt` asks for, compiled the
 *    way the Play Store or `profileinstaller` does it. This is what users get.
 *  - [startupFullyCompiled]: everything compiled — the ceiling the other two
 *    are measured against.
 *
 * The gap between the first two is what the profile is worth, and the gap
 * between the second and third is what is still left on the table.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @Before
    fun onboard() = ensureOnboarded()

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun startupNoCompilation() = startup(CompilationMode.None())

    @Test
    fun startupWithProfile() =
        startup(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    @Test
    fun startupFullyCompiled() = startup(CompilationMode.Full())

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = { pressHome() },
    ) {
        startActivityAndWait()
    }
}
