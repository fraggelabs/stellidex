package com.stellidex.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Mäter kallstarten – tiden tills himlen med namn syns (reportFullyDrawn) – utan och med Baseline
 * Profile. Mål: under 2 s på S25, helst under 1 s.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun utanProfil() = startup(CompilationMode.None())

    @Test
    fun medProfil() = startup(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 8,
        setupBlock = {
            // Platsfrågan skulle annars stå i vägen för himlen.
            device.executeShellCommand("pm grant $PACKAGE android.permission.ACCESS_COARSE_LOCATION")
            pressHome()
        },
    ) {
        startActivityAndWait()
    }
}
