package com.smsnova.messenger.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() {
        baselineProfileRule.collect(
            packageName = "com.smsnova.messenger",
        ) {
            startActivityAndWait()
            // Scroll inbox
            device.wait(androidx.test.uiautomator.Until.hasObject(By.pkg("com.smsnova.messenger").depth(0)), 5000)
            // Swipe tabs and open chat would require UI selectors; left as manual extension.
        }
    }
}
