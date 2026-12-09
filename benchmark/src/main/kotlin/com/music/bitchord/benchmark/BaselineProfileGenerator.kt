package com.music.bitchord.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the profile for `app/src/main/baseline-prof.txt`: the methods the
 * start and the first scroll actually run, in place of the whole-package
 * wildcards the file carries today.
 *
 * Needs a device on API 33+ (or a rooted one). See README.md for running it and
 * for where the result goes.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @Before
    fun onboard() = ensureOnboarded()

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = TARGET_PACKAGE,
        // Rounds until the profile stops growing, so a method reached only
        // after the JIT warms up is still caught.
        includeInStartupProfile = true,
    ) {
        coldStart()
        scrollFirstList()
    }
}
