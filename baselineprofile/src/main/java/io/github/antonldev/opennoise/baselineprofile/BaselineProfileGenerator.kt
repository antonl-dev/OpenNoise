package io.github.antonldev.opennoise.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates an ART baseline profile covering cold startup, 2D genre map panning,
 * 3D globe rendering, random genre flights, mini-player interaction, and sheets.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            packageName = "io.github.antonldev.opennoise",
            includeInStartupProfile = true,
        ) {
            pressHome()
            startActivityAndWait()

            device.wait(Until.hasObject(By.text("Search")), 5_000)
            device.waitForIdle()

            val w = device.displayWidth
            val h = device.displayHeight

            // 1. Pan the 2D genre map and press Random a few times
            device.swipe(w * 3 / 4, h / 2, w / 4, h / 2, 18)
            device.waitForIdle()
            device.swipe(w / 2, h / 3, w / 2, h * 2 / 3, 18)
            device.waitForIdle()
            repeat(3) {
                device.findObject(By.desc("Random genre"))?.click()
                device.waitForIdle()
            }

            // 2. Switch to 3D Globe, pan/rotate it, and press Random a few times
            device.findObject(By.desc("Toggle 3D Globe"))?.let { toggle ->
                toggle.click()
                device.waitForIdle()
                device.swipe(w * 3 / 4, h / 2, w / 4, h / 2, 20)
                device.waitForIdle()
                device.swipe(w / 2, h * 2 / 5, w / 2, h * 3 / 5, 20)
                device.waitForIdle()
                repeat(3) {
                    device.findObject(By.desc("Random genre"))?.click()
                    device.waitForIdle()
                }
            }

            // 3. Open Favorites and Settings sheets
            device.findObject(By.text("Favorites"))?.let {
                it.click()
                device.waitForIdle()
                device.pressBack()
                device.waitForIdle()
            }
            device.findObject(By.text("Settings"))?.let {
                it.click()
                device.waitForIdle()
                device.pressBack()
                device.waitForIdle()
            }
        }
    }
}
