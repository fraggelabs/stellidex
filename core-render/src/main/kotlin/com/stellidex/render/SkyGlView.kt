package com.stellidex.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.Surface
import android.view.SurfaceHolder

/**
 * Ytan som himlen ritas på. En vanlig Android-vy (inte Compose) eftersom OpenGL behöver en egen
 * rityta; den bäddas in i Compose-gränssnittet och text/knappar ritas ovanpå.
 */
@SuppressLint("ViewConstructor")
class SkyGlView(context: Context, renderer: SkyRenderer) : GLSurfaceView(context) {

    init {
        setEGLContextClientVersion(3)
        // Behåll grafikminnet när appen pausas, så att vi slipper ladda upp katalogen igen.
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        // Be om skärmens högsta bildfrekvens (120 Hz på S25 och Tab S9+). Utan detta kan Samsungs
        // adaptiva bildfrekvens falla tillbaka till 60 Hz när man inte rör skärmen.
        val maxRefreshRate = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: return
        holder.surface.setFrameRate(maxRefreshRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
    }
}
