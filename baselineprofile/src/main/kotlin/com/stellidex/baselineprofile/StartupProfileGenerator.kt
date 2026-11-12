package com.stellidex.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Tar fram Baseline Profile: vilken kod som körs när appen startar och himlen ritas. Android
 * förkompilerar den koden vid installation, så att även första starten går fort.
 */
@RunWith(AndroidJUnit4::class)
class StartupProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        // Platsfrågan skulle annars stå i vägen för himlen.
        device.executeShellCommand("pm grant $PACKAGE android.permission.ACCESS_COARSE_LOCATION")
        pressHome()
        // Väntar tills appen själv säger att himlen syns (reportFullyDrawn).
        startActivityAndWait()
        // Ett par sekunder med himlen igång, så att även ritningen per bildruta kommer med.
        device.waitForIdle()
        Thread.sleep(3000)
    }
}

internal const val PACKAGE = "com.stellidex.app"
