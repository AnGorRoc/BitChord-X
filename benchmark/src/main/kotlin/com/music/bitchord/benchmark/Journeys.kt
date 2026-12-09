package com.music.bitchord.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until

/** The package under test: the `benchmark` build of :app for the flavour this module was built with. */
const val TARGET_PACKAGE: String = BuildConfig.TARGET_PACKAGE

/** How long to wait for the first screen to settle before giving up on a journey. */
private const val SETTLE_MS = 5_000L

/**
 * Cold start to the first drawn screen. Shared by the startup benchmark and the
 * profile generator so that what is measured is what gets compiled ahead of time.
 */
fun MacrobenchmarkScope.coldStart() {
    pressHome()
    startActivityAndWait()
}

/**
 * Scrolls whatever list the first screen leads with, down and back.
 *
 * Found by being scrollable rather than by id: the home feed depends on the
 * account and on what the server returned, so there is no fixed element to
 * wait for. A screen with nothing scrollable (a first launch asking for a
 * sign-in, say) simply has nothing to scroll, and the journey ends there.
 */
fun MacrobenchmarkScope.scrollFirstList() {
    val list = device.wait(Until.findObject(By.scrollable(true)), SETTLE_MS) ?: return
    // Keep clear of the system gesture edges, which would pull the shade or go back.
    list.setGestureMargin(device.displayWidth / 5)
    repeat(3) {
        list.fling(Direction.DOWN)
        device.waitForIdle()
    }
    repeat(3) {
        list.fling(Direction.UP)
        device.waitForIdle()
    }
}

/**
 * Gets a freshly installed app past its first-run screens — name, the two sign-in
 * offers and the telemetry consent — to the empty-account Home, which loads songs
 * and scrolls. Gradle removes the app after every run, so every run starts here.
 *
 * Telemetry is turned off, so a benchmark run sends nothing. Matched by the
 * English text of the screens; a device in another language needs its own words.
 */
fun ensureOnboarded() {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    device.pressHome()
    device.executeShellCommand("am start -n $TARGET_PACKAGE/com.music.bitchord.MainActivity")
    val steps = listOf("Skip sign in", "Maybe later", "Choose what is sent", "Nothing is sent.", "Change anyway")
    repeat(20) {
        // Home is composed under the first-run screens, its nav bar included, so
        // seeing it says nothing until no first-run screen is left over it.
        device.wait(Until.hasObject(By.desc("Home")), 1_500)
        val firstRun = device.hasObject(By.text("What should we call you?")) ||
            steps.any { device.hasObject(By.text(it)) }
        if (!firstRun && device.hasObject(By.desc("Home"))) return
        val clicked = steps
            .firstNotNullOfOrNull { text -> device.findObject(By.text(text))?.also { it.click() } }
        if (clicked == null && device.hasObject(By.text("What should we call you?"))) {
            // The name field has no accessible id: a tap in its place, then the name.
            device.click(device.displayWidth / 2, device.displayHeight * 77 / 100)
            device.executeShellCommand("input text bench")
            device.findObject(By.text("Next"))?.click()
        }
        device.waitForIdle()
    }
    error("Still on the first-run screens: whatever ran next would measure them, not Home")
}
