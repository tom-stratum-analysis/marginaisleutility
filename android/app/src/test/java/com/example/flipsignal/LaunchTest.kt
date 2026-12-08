package com.example.flipsignal

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LaunchTest {
    @Test
    fun mainActivityLaunchesWithoutCrashing() {
        Robolectric.buildActivity(MainActivity::class.java).setup().close()
    }

    @Test
    fun settingsActivityLaunchesWithoutCrashing() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().close()
    }

    @Test
    fun crashActivityLaunchesWithoutCrashing() {
        Robolectric.buildActivity(CrashActivity::class.java).setup().close()
    }
}
