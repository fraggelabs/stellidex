package com.stellidex.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.HandlerThread
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder

/**
 * Ytan som himlen ritas på. En vanlig Android-vy (inte Compose) eftersom OpenGL behöver en egen
 * rityta; den bäddas in i Compose-gränssnittet och text/knappar ritas ovanpå.
 *
 * Takten: en egen tråd lyssnar på skärmens uppdateringar (vsync), räknar ut kameran och ber om en
 * ny bild varje gång. Eftersom tråden inte är appens gränssnittstråd går himlen mjukt även om
 * gränssnittet någon gång hinner för sent med en bildruta. Textlagret hämtar kameran för sin egen
 * bildrutas tid (se [SkyRenderer.cameraAt]).
 *
 * Undantaget är när man styr himlen med fingret ([uiDriven]): då räknar gränssnittstråden ut kameran,
 * efter att fingrets rörelse har kommit in (se [SkyRenderer.requestFrame]).
 *
 * Ett alternativ provades (2026-11): himlen i samma bildlager som namnen (TextureView). Namnen satt
 * då exakt fast vid sina stjärnor, men himlen nådde skärmen en uppdatering senare och kändes seg.
 * Det här sättet valdes för att det är rappare; namnen kan släpa en aning vid mycket snabba vridningar.
 */
@SuppressLint("ViewConstructor")
class SkyGlView(context: Context, private val renderer: SkyRenderer) : GLSurfaceView(context) {

    /** true medan himlen styrs med fingret; då driver gränssnittet bildrutorna i stället för vsync-tråden. */
    @Volatile
    var uiDriven: () -> Boolean = { false }

    /**
     * true medan himlen ska stå still bakom något som täcker den (helskärmssökningen): bilden ligger
     * kvar, men inga nya ritas och vsync-tråden vilar för att spara batteri. Ytan behålls, så att
     * himlen syns direkt när den släpps.
     */
    @Volatile
    var frozen = false
        set(value) {
            if (field == value) return
            field = value
            if (!value && ticking) {
                vsyncHandler?.post { Choreographer.getInstance().postFrameCallback(onVsync) }
            }
        }

    private var vsyncThread: HandlerThread? = null
    private var vsyncHandler: Handler? = null

    @Volatile
    private var ticking = false

    private val onVsync = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!ticking || frozen) return
            if (!uiDriven()) {
                renderer.requestFrame(frameTimeNanos)
                requestRender()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        setEGLContextClientVersion(3)
        // Behåll grafikminnet när appen pausas, så att vi slipper ladda upp katalogen igen.
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    override fun onResume() {
        super.onResume()
        if (ticking) return
        val thread = HandlerThread("sky-vsync").also { it.start() }
        val handler = Handler(thread.looper)
        vsyncThread = thread
        vsyncHandler = handler
        ticking = true
        // Choreographer hör till tråden den hämtas på; därför hämtas den på vsync-tråden.
        if (!frozen) handler.post { Choreographer.getInstance().postFrameCallback(onVsync) }
    }

    override fun onPause() {
        ticking = false
        vsyncHandler = null
        vsyncThread?.quitSafely()
        vsyncThread = null
        super.onPause()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        // Be om skärmens högsta bildfrekvens (120 Hz på S25 och Tab S9+). Utan detta kan Samsungs
        // adaptiva bildfrekvens falla tillbaka till 60 Hz när man inte rör skärmen.
        val maxRefreshRate = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: return
        holder.surface.setFrameRate(maxRefreshRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
    }
}
