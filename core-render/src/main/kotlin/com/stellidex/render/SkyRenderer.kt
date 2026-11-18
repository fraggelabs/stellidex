package com.stellidex.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.stellidex.astro.unitVector
import com.stellidex.catalog.Constellation
import com.stellidex.catalog.StarCatalog
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Ritar himlen med OpenGL ES 3.
 *
 * Stjärnor och stjärnbildslinjer laddas upp till grafikkortet en enda gång. Varje bildruta skickas
 * sedan bara en vridningsmatris – grafikkortet gör resten. Därför räcker det gott till 120 bilder/s.
 *
 * Ritordning: himmel → linjer → stjärnor → galax/planeter/måne/sol → mark → trädlinje.
 */
class SkyRenderer(
    private val catalog: StarCatalog,
    private val constellations: List<Constellation>,
    /** true för stjärnor som har ett eget namn. Bara de ritas – allt som syns ska gå att trycka på och få ett svar. */
    private val namedStars: BooleanArray,
    private val camera: CameraController,
    /** Pixlar per dp – skärmens täthet. Gör att stjärnor blir lika stora på alla skärmar. */
    private val density: Float,
    /** Vintergatans bild (plate carrée i himmelskoordinater); läses när grafiken startar. */
    private val milkyWayImage: (() -> android.graphics.Bitmap?)? = null,
) : GLSurfaceView.Renderer {

    /** Sätts av appen ungefär en gång per sekund. */
    @Volatile
    var scene: SkyScene? = null

    /** 0 = vanliga färger, 1 = rött nattläge. */
    @Volatile
    var nightMode: Float = 0f

    @Volatile
    var showConstellationLines: Boolean = true

    @Volatile
    var showStars: Boolean = true

    /** Sol, måne och planeter. */
    @Volatile
    var showSolarSystem: Boolean = true

    @Volatile
    var showGalaxy: Boolean = true

    /** Vintergatans band på himlen. */
    /** Temats färger för himlen och stjärnbildslinjerna. */
    @Volatile
    var palette: SkyPalette = SkyPalette.DEFAULT

    @Volatile
    var showMilkyWay: Boolean = true

    private var milkyWayTexture = 0

    /** Index för stjärnbilden mitt i bild (tonas upp), eller −1. */
    @Volatile
    var highlightedConstellation: Int = -1

    private val highlight = FloatArray(constellations.size)
    private val lineFirst = IntArray(constellations.size)
    private val lineCount = IntArray(constellations.size)
    private var lastFrameNanos = 0L

    /**
     * Senast uträknade kameran: den som himlen ritas med. Räknas ut en gång per skärmuppdatering
     * i [requestFrame], av en enda tråd i taget.
     */
    @Volatile
    var frameCamera: FrameCamera? = null
        private set

    private var latestTime = Long.MIN_VALUE
    private val lock = Any()

    /** De senaste kamerorna med sina tider, så att textlagret kan hämta den för sin egen bildruta. */
    private val history = arrayOfNulls<FrameCamera>(HISTORY)
    private val historyTimes = LongArray(HISTORY)
    private var historyNext = 0

    @Volatile
    private var width = 1

    @Volatile
    private var height = 1

    private val prepWorldToEye = FloatArray(9)
    private val prepEquatorialToEye = FloatArray(9)

    private var starProgram = 0
    private var flatProgram = 0
    private var spriteProgram = 0

    private var starVao = 0
    private var lineVao = 0
    private var groundVao = 0
    private var skyVao = 0
    private var treeVao = 0
    private var skyVertexCount = 0
    private var treeVertexCount = 0
    private var domeProgram = 0
    private var emptyVao = 0
    private var lineVertexCount = 0
    private var groundVertexCount = 0

    private val worldToEye = FloatArray(9)
    private val equatorialToEye = FloatArray(9)
    private val eye = FloatArray(3)
    private val sunEye = FloatArray(3)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        starProgram = buildProgram(Shaders.STAR_VERTEX, Shaders.STAR_FRAGMENT)
        flatProgram = buildProgram(Shaders.FLAT_VERTEX, Shaders.FLAT_FRAGMENT)
        spriteProgram = buildProgram(Shaders.SPRITE_VERTEX, Shaders.SPRITE_FRAGMENT)

        starVao = uploadStars()
        lineVao = uploadConstellationLines()
        domeProgram = buildProgram(Shaders.DOME_VERTEX, Shaders.DOME_FRAGMENT)
        uploadHemisphere(upper = false).let { (vao, count) -> groundVao = vao; groundVertexCount = count }
        uploadHemisphere(upper = true).let { (vao, count) -> skyVao = vao; skyVertexCount = count }
        uploadTreeline().let { (vao, count) -> treeVao = vao; treeVertexCount = count }
        emptyVao = IntArray(1).also { GLES30.glGenVertexArrays(1, it, 0) }[0]
        milkyWayTexture = uploadMilkyWay()

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = max(width, 1)
        this.height = max(height, 1)
        GLES30.glViewport(0, 0, width, height)
    }

    /**
     * Räknar ut kameran för skärmuppdateringen med tiden [frameTimeNanos]. Anropas en gång per
     * uppdatering: från vsync-tråden när himlen följer enheten, från gränssnittstråden när man styr
     * med fingret (då har fingrets rörelse för bildrutan redan kommit in – annars hinner den ibland
     * med och ibland inte, och himlen rör sig ojämnt).
     */
    fun requestFrame(frameTimeNanos: Long) = synchronized(lock) {
        if (frameTimeNanos <= latestTime) return@synchronized
        latestTime = frameTimeNanos
        computeCamera(frameTimeNanos)?.let {
            frameCamera = it
            history[historyNext] = it
            historyTimes[historyNext] = frameTimeNanos
            historyNext = (historyNext + 1) % HISTORY
        }
    }

    /**
     * Kameran som himlen visar vid skärmuppdateringen [frameTimeNanos], så att namnen ritas med
     * samma kamera som stjärnorna under dem.
     *
     * - Textlagret kan hinna före himlens tråd till samma uppdatering. Då räknas kameran ut här, så att
     *   namnen inte ritas med förra uppdateringens kamera (det syntes som att namnen hackade när himlen
     *   följde telefonen, men inte när man styrde med fingret). Himlens tråd får sedan samma kamera.
     * - Textlagret kan också ligga efter, så att nästa uppdaterings kamera redan är uträknad. Då tas
     *   den senaste kameran som inte är nyare än [frameTimeNanos] – den som himlen visade då, även om
     *   himlens tråd skulle ha hoppat över just den uppdateringen.
     */
    fun cameraAt(frameTimeNanos: Long): FrameCamera? = synchronized(lock) {
        if (frameTimeNanos > latestTime) requestFrame(frameTimeNanos)
        var best: FrameCamera? = null
        var bestTime = Long.MIN_VALUE
        for (i in 0 until HISTORY) {
            val c = history[i] ?: continue
            val t = historyTimes[i]
            if (t <= frameTimeNanos + SAME_FRAME_NANOS && t > bestTime) { best = c; bestTime = t }
        }
        best ?: frameCamera
    }

    private fun computeCamera(frameTimeNanos: Long): FrameCamera? {
        val fovDeg = camera.onFrame(frameTimeNanos, prepWorldToEye)
        val scene = scene ?: return null
        val w = width
        val h = height
        // Synfältet gäller skärmens kortaste sida; den andra sidan följer bildförhållandet.
        val halfShort = (2.0 * tan(Math.toRadians(fovDeg / 4.0))).toFloat() // stereografisk projektion
        val halfX: Float
        val halfY: Float
        if (w <= h) {
            halfX = halfShort
            halfY = halfShort * h / w
        } else {
            halfY = halfShort
            halfX = halfShort * w / h
        }
        multiply(prepWorldToEye, scene.equatorialToLocal, prepEquatorialToEye)
        val up = scene.equatorialToLocal.copyOfRange(6, 9)
        return FrameCamera(prepWorldToEye.copyOf(), prepEquatorialToEye.copyOf(), up, w, h, halfX, halfY, fovDeg)
    }

    override fun onDrawFrame(gl: GL10?) {
        val night = nightMode
        GLES30.glClearColor(lerp(palette.zenith[0], 0.035f, night), lerp(palette.zenith[1], 0f, night), lerp(palette.zenith[2], 0f, night), 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val scene = scene ?: return
        val frame = frameCamera ?: return
        frame.worldToEye.copyInto(worldToEye)
        frame.equatorialToEye.copyInto(equatorialToEye)
        val halfX = frame.halfX
        val halfY = frame.halfY
        val fovDeg = frame.fovDeg

        drawSky(halfX, halfY, night)
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1e9f).coerceIn(0.001f, 0.1f)
        lastFrameNanos = now
        if (showConstellationLines) drawConstellationLines(halfX, halfY, night, dt)
        if (showStars) drawStars(halfX, halfY, fovDeg, night)
        drawSprites(scene, frame, halfX, halfY, night)
        drawGround(halfX, halfY, night)
    }

    // --- Ritning ---

    /**
     * Stjärnbildernas linjer. Alla ritas svagt; den som ligger mitt i bild tonas mjukt upp och får
     * ett diffust sken runt linjerna (som i Stellarium). Tonen glider över på ungefär en halv sekund,
     * så att det aldrig blinkar när man sveper förbi.
     */
    private fun drawConstellationLines(halfX: Float, halfY: Float, night: Float, dtSeconds: Float) {
        // Uppdatera varje figurs ton mot sitt mål: 1 för den i mitten, 0 för övriga.
        val target = highlightedConstellation
        val step = (dtSeconds / HIGHLIGHT_FADE_SECONDS).coerceAtMost(1f)
        for (c in highlight.indices) {
            val goal = if (c == target) 1f else 0f
            highlight[c] += (goal - highlight[c]) * (1f - kotlin.math.exp(-step * 3f))
        }

        GLES30.glUseProgram(flatProgram)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        setMatrix(flatProgram, "uToEye", equatorialToEye)
        GLES30.glUniform2f(uniform(flatProgram, "uHalf"), halfX, halfY)
        GLES30.glBindVertexArray(lineVao)
        val line = palette.line
        val r = lerp(line[0], 0.56f, night)
        val g = lerp(line[1], 0.16f, night)
        val b = lerp(line[2], 0.13f, night)
        val color = uniform(flatProgram, "uColor")

        // Skenet: breda, nästan genomskinliga linjer bakom de upptonade figurerna.
        for (c in highlight.indices) {
            val h = highlight[c]
            if (h < 0.01f) continue
            GLES30.glLineWidth(density * 7f)
            GLES30.glUniform4f(color, r, g, b, 0.06f * h)
            GLES30.glDrawArrays(GLES30.GL_LINES, lineFirst[c], lineCount[c])
            GLES30.glLineWidth(density * 3.5f)
            GLES30.glUniform4f(color, r, g, b, 0.10f * h)
            GLES30.glDrawArrays(GLES30.GL_LINES, lineFirst[c], lineCount[c])
        }
        // Själva linjerna: svaga för alla, starkare för den i mitten.
        GLES30.glLineWidth(max(1f, density * 0.6f))
        for (c in highlight.indices) {
            val h = highlight[c]
            GLES30.glLineWidth(max(1f, density * (0.6f + 0.6f * h)))
            GLES30.glUniform4f(color, r, g, b, BASE_LINE_ALPHA + (0.85f - BASE_LINE_ALPHA) * h)
            GLES30.glDrawArrays(GLES30.GL_LINES, lineFirst[c], lineCount[c])
        }
    }

    /** Hur upptonad varje stjärnbild är just nu, 0–1. Läses av textlagret för att tona namnen i takt. */
    fun constellationHighlight(index: Int): Float = highlight.getOrElse(index) { 0f }

    private fun drawStars(halfX: Float, halfY: Float, fovDeg: Float, night: Float) {
        GLES30.glUseProgram(starProgram)
        // Additiv blandning: överlappande stjärnor adderar ljus, precis som i verkligheten.
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        setMatrix(starProgram, "uToEye", equatorialToEye)
        GLES30.glUniform2f(uniform(starProgram, "uHalf"), halfX, halfY)
        GLES30.glUniform1f(uniform(starProgram, "uLimitMag"), limitingMagnitude(fovDeg))
        GLES30.glUniform1f(uniform(starProgram, "uDp"), density)
        GLES30.glUniform1f(uniform(starProgram, "uNight"), night)
        GLES30.glUniform1f(uniform(starProgram, "uWhiteStars"), if (palette.whiteStars) 1f else 0f)
        GLES30.glBindVertexArray(starVao)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, catalog.size)
    }

    private fun drawSprites(scene: SkyScene, frame: FrameCamera, halfX: Float, halfY: Float, night: Float) {
        GLES30.glUseProgram(spriteProgram)
        // "Förmultiplicerad" blandning: månens mörka sida täcker stjärnorna bakom.
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUniform2f(uniform(spriteProgram, "uHalf"), halfX, halfY)
        GLES30.glUniform1f(uniform(spriteProgram, "uNight"), night)
        GLES30.glBindVertexArray(emptyVao)

        val pixelsPerDegree = frame.pixelsPerDegree
        val hasSun = scene.sunDirection?.let { rotate(equatorialToEye, it, sunEye); true } ?: false

        for (sprite in scene.sprites) {
            if (sprite.kind == SkySprite.Kind.GALAXY && !showGalaxy) continue
            if (sprite.kind != SkySprite.Kind.GALAXY && !showSolarSystem) continue
            rotate(equatorialToEye, sprite.direction, eye)
            if (eye[2] > FrameCamera.BEHIND_LIMIT) continue // bakom oss

            var limbCos = 1f
            var limbSin = 0f
            val size: Float
            when (sprite.kind) {
                SkySprite.Kind.PLANET -> {
                    val b = max(PLANET_SIZE_REFERENCE_MAG - sprite.magnitude, 0f)
                    val radius = density * max(2.2f, (0.75f + 0.42f * b.pow(1.15f)) * 1.15f)
                    size = radius * 2f * 2.4f
                }
                SkySprite.Kind.SUN -> {
                    // Skivan ritas förstorad – i verklig storlek (0,5°) vore den bara en prick.
                    val disc = max(sprite.angularDiameterDeg.coerceAtLeast(2.2f) * pixelsPerDegree, 18f * density)
                    size = disc / 0.33f
                }
                SkySprite.Kind.MOON -> {
                    val disc = max(sprite.angularDiameterDeg.coerceAtLeast(1.8f) * pixelsPerDegree, 16f * density)
                    size = disc / 0.62f
                    if (hasSun) {
                        // Riktningen mot solen, sedd på skärmen: dit ska månens ljusa sida peka.
                        // Ta ett litet steg från månen mot solen och se åt vilket håll det går på skärmen.
                        val dot = sunEye[0] * eye[0] + sunEye[1] * eye[1] + sunEye[2] * eye[2]
                        val step = 0.02f
                        val nx = eye[0] + (sunEye[0] - eye[0] * dot) * step
                        val ny = eye[1] + (sunEye[1] - eye[1] * dot) * step
                        val nz = eye[2] + (sunEye[2] - eye[2] * dot) * step
                        val here = 2f / (1f - eye[2])
                        val there = 2f / (1f - nz)
                        val angle = atan2(ny * there - eye[1] * here, nx * there - eye[0] * here)
                        limbCos = cos(angle)
                        limbSin = sin(angle)
                    }
                }
                SkySprite.Kind.GALAXY -> {
                    size = max(sprite.angularDiameterDeg * pixelsPerDegree, 26f * density)
                    limbCos = GALAXY_TILT_COS
                    limbSin = GALAXY_TILT_SIN
                }
            }

            GLES30.glUniform3f(uniform(spriteProgram, "uEye"), eye[0], eye[1], eye[2])
            GLES30.glUniform1f(uniform(spriteProgram, "uSize"), min(size, MAX_POINT_SIZE))
            GLES30.glUniform1i(uniform(spriteProgram, "uKind"), sprite.kind.shaderId)
            GLES30.glUniform3f(uniform(spriteProgram, "uColor"), sprite.color[0], sprite.color[1], sprite.color[2])
            GLES30.glUniform1f(uniform(spriteProgram, "uPhase"), sprite.illuminatedFraction)
            GLES30.glUniform2f(uniform(spriteProgram, "uLimb"), limbCos, limbSin)
            GLES30.glDrawArrays(GLES30.GL_POINTS, 0, 1)
        }
    }

    /** Himlen: mörkblå rakt upp, något ljusare ner mot horisonten – som en klar natt. */
    private fun drawSky(halfX: Float, halfY: Float, night: Float) {
        GLES30.glUseProgram(domeProgram)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ZERO)
        setMatrix(domeProgram, "uToEye", worldToEye)
        GLES30.glUniform2f(uniform(domeProgram, "uHalf"), halfX, halfY)
        GLES30.glUniform3f(
            uniform(domeProgram, "uZenith"),
            lerp(palette.zenith[0], 0.035f, night), lerp(palette.zenith[1], 0f, night), lerp(palette.zenith[2], 0f, night),
        )
        GLES30.glUniform3f(
            uniform(domeProgram, "uHorizon"),
            lerp(palette.horizon[0], 0.09f, night), lerp(palette.horizon[1], 0f, night), lerp(palette.horizon[2], 0f, night),
        )
        // Inget sken i nattläget: där är horisonten redan ljusare röd än träden.
        val glow = palette.horizonGlow
        GLES30.glUniform3f(uniform(domeProgram, "uHorizonGlow"), glow[0] * (1f - night), glow[1] * (1f - night), glow[2] * (1f - night))
        // Vintergatan i samma ritning: kupolens lokala riktning vrids tillbaka till himmelskoordinater.
        val scene = scene
        val strength = if (showMilkyWay && milkyWayTexture != 0 && scene != null) MILKY_WAY_STRENGTH else 0f
        GLES30.glUniform1f(uniform(domeProgram, "uMilkyWayStrength"), strength)
        GLES30.glUniform1f(uniform(domeProgram, "uNight"), night)
        if (strength > 0f && scene != null) {
            val m = scene.equatorialToLocal
            // Transponatet av en rotation är dess invers: lokalt → himmelskoordinater.
            val localToEq = floatArrayOf(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8])
            setMatrix(domeProgram, "uLocalToEq", localToEq)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, milkyWayTexture)
            GLES30.glUniform1i(uniform(domeProgram, "uMilkyWay"), 0)
        }
        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, skyVertexCount)
    }

    /** Laddar upp Vintergatans bild en gång. Saknas den ritas himlen utan. */
    private fun uploadMilkyWay(): Int {
        val bitmap = runCatching { milkyWayImage?.invoke() }.getOrNull() ?: return 0
        val id = IntArray(1).also { GLES30.glGenTextures(1, it, 0) }[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        // Runt i rektascension, men inte förbi polerna.
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        android.opengl.GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return id
    }

    private fun drawGround(halfX: Float, halfY: Float, night: Float) {
        GLES30.glUseProgram(flatProgram)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        setMatrix(flatProgram, "uToEye", worldToEye)
        GLES30.glUniform2f(uniform(flatProgram, "uHalf"), halfX, halfY)

        // Marken: nästan ogenomskinlig, så att man anar vad som finns under horisonten.
        GLES30.glUniform4f(
            uniform(flatProgram, "uColor"),
            lerp(0.035f, 0.04f, night), lerp(0.031f, 0f, night), lerp(0.075f, 0f, night), 0.95f,
        )
        GLES30.glBindVertexArray(groundVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, groundVertexCount)

        // Trädlinjen: helt ogenomskinlig siluett, en aning mörkare än marken.
        GLES30.glUniform4f(
            uniform(flatProgram, "uColor"),
            lerp(0.022f, 0.03f, night), lerp(0.018f, 0f, night), lerp(0.050f, 0f, night), 1f,
        )
        GLES30.glBindVertexArray(treeVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, treeVertexCount)
    }

    /** Ju mer inzoomat, desto svagare stjärnor visas – annars blir vidvinkelbilden grötig. */

    // --- Uppladdning till grafikkortet (görs en gång) ---

    private fun uploadStars(): Int {
        val figureStars = HashSet<Int>().also { set -> constellations.forEach { c -> c.lineHipPairs.forEach { set += it } } }
        val data = FloatArray(catalog.size * 8)
        for (i in 0 until catalog.size) {
            val v = unitVector(catalog.raDeg[i].toDouble(), catalog.decDeg[i].toDouble())
            val color = starColor(catalog.colorIndexBV[i])
            val o = i * 8
            data[o] = v[0].toFloat()
            data[o + 1] = v[1].toFloat()
            data[o + 2] = v[2].toFloat()
            data[o + 3] = catalog.magnitude[i]
            data[o + 4] = color[0]
            data[o + 5] = color[1]
            data[o + 6] = color[2]
            // 0 = ritas inte, 1 = namngiven stjärna, 2 = namngiven stjärna som dessutom är hörn i en figur
            data[o + 7] = if (!namedStars[i]) 0f else if (catalog.hip[i] in figureStars) 2f else 1f
        }
        val vao = createVertexArray(data)
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 4 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 7 * 4)
        return vao
    }

    private fun uploadConstellationLines(): Int {
        val points = ArrayList<Float>()
        for ((c, constellation) in constellations.withIndex()) {
            lineFirst[c] = points.size / 3
            for (hip in constellation.lineHipPairs) {
                val index = catalog.indexOfHip(hip)
                if (index < 0) continue
                val v = unitVector(catalog.raDeg[index].toDouble(), catalog.decDeg[index].toDouble())
                points += v[0].toFloat()
                points += v[1].toFloat()
                points += v[2].toFloat()
            }
            lineCount[c] = points.size / 3 - lineFirst[c]
        }
        lineVertexCount = points.size / 3
        return createPositionArray(points.toFloatArray())
    }

    /** En halv sfär uppdelad i trianglar: övre halvan är himlen, undre halvan är marken. */
    private fun uploadHemisphere(upper: Boolean): Pair<Int, Int> {
        // Tätt nät: Vintergatans bild läses per bildpunkt men riktningen interpoleras mellan hörnen.
        val rings = 18
        val segments = 128
        val sign = if (upper) 1.0 else -1.0
        val points = ArrayList<Float>()
        for (ring in 0 until rings) {
            val near = sign * 90.0 * ring / rings
            val far = sign * 90.0 * (ring + 1) / rings
            for (segment in 0 until segments) {
                val a0 = 360.0 * segment / segments
                val a1 = 360.0 * (segment + 1) / segments
                points.addDirection(a0, near); points.addDirection(a0, far); points.addDirection(a1, near)
                points.addDirection(a1, near); points.addDirection(a0, far); points.addDirection(a1, far)
            }
        }
        return createPositionArray(points.toFloatArray()) to points.size / 3
    }

    /**
     * Trädlinjen: en mörk siluett av granskog runt hela horisonten. Formerna slumpas fram med ett
     * fast frö, så skogen ser likadan ut varje gång appen startar.
     *
     * Består av ett lågt, böljande band (skogsbrynet) och enskilda granar som sticker upp ur det.
     * Granarna är som högst ca 5° – ungefär som en skogskant en bit bort.
     */
    private fun uploadTreeline(): Pair<Int, Int> {
        val random = java.util.Random(11)
        val points = ArrayList<Float>()
        fun triangle(az1: Double, alt1: Double, az2: Double, alt2: Double, az3: Double, alt3: Double) {
            points.addDirection(az1, alt1); points.addDirection(az2, alt2); points.addDirection(az3, alt3)
        }
        // Brynets höjd varierar mjukt runt horisonten (0,1°–1,7°).
        fun edgeHeight(az: Double) = 0.9 + 0.5 * sin(Math.toRadians(az * 3)) + 0.3 * sin(Math.toRadians(az * 7 + 40))

        for (az in 0 until 360) {
            val a0 = az.toDouble()
            val a1 = a0 + 1.0
            triangle(a0, -1.0, a1, -1.0, a0, edgeHeight(a0))
            triangle(a1, -1.0, a1, edgeHeight(a1), a0, edgeHeight(a0))
        }

        var az = 0.0
        while (az < 360.0) {
            // Skogen är tätare och högre åt vissa håll, glesare åt andra.
            val thickness = 0.55 + 0.45 * sin(Math.toRadians(az * 2 + 20))
            val height = (1.6 + random.nextDouble() * 3.2) * (0.5 + 0.5 * thickness)
            val width = height * (0.42 + random.nextDouble() * 0.18)
            val base = edgeHeight(az) - 0.3
            // En gran: tre trianglar staplade på varandra, smalare uppåt.
            for (tier in 0..2) {
                val bottom = base + height * 0.27 * tier
                val top = if (tier == 2) base + height else bottom + height * 0.5
                val halfWidth = width / 2 * (1 - 0.26 * tier)
                triangle(az - halfWidth, bottom, az + halfWidth, bottom, az, top)
            }
            az += width * (0.55 + random.nextDouble() * 0.9) / max(thickness, 0.35)
        }
        return createPositionArray(points.toFloatArray()) to points.size / 3
    }

    /** Lägger till enhetsvektorn (öster, norr, upp) för ett väderstreck och en höjd, i grader. */
    private fun ArrayList<Float>.addDirection(azimuthDeg: Double, altitudeDeg: Double) {
        val az = Math.toRadians(azimuthDeg)
        val alt = Math.toRadians(altitudeDeg)
        this += (cos(alt) * sin(az)).toFloat()
        this += (cos(alt) * cos(az)).toFloat()
        this += sin(alt).toFloat()
    }

    private fun createPositionArray(data: FloatArray): Int {
        val vao = createVertexArray(data)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 3 * 4, 0)
        return vao
    }

    private fun createVertexArray(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES30.glGenVertexArrays(1, ids, 0)
        val vao = ids[0]
        GLES30.glBindVertexArray(vao)
        GLES30.glGenBuffers(1, ids, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buffer.put(data).position(0)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buffer, GLES30.GL_STATIC_DRAW)
        return vao
    }

    // --- Hjälpfunktioner ---

    private val uniformCache = HashMap<Long, Int>()

    private fun uniform(program: Int, name: String): Int {
        val key = program.toLong() shl 32 or (name.hashCode().toLong() and 0xFFFFFFFFL)
        return uniformCache.getOrPut(key) { GLES30.glGetUniformLocation(program, name) }
    }

    private fun setMatrix(program: Int, name: String, rowMajor: FloatArray) {
        // transpose = true: våra matriser är radvisa, OpenGL lagrar kolumnvis.
        GLES30.glUniformMatrix3fv(uniform(program, name), 1, true, rowMajor, 0)
    }

    private fun buildProgram(vertexSource: String, fragmentSource: String): Int {
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, compile(GLES30.GL_VERTEX_SHADER, vertexSource))
        GLES30.glAttachShader(program, compile(GLES30.GL_FRAGMENT_SHADER, fragmentSource))
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "Shader-länkning misslyckades: ${GLES30.glGetProgramInfoLog(program)}" }
        uniformCache.clear()
        return program
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES30.GL_TRUE) { "Shader-kompilering misslyckades: ${GLES30.glGetShaderInfoLog(shader)}" }
        return shader
    }

    companion object {
        /** Så många skärmuppdateringar bakåt som kamerorna sparas. */
        private const val HISTORY = 8

        /** Marginal när två bildrutors tider jämförs: samma skärmuppdatering kan skilja några mikrosekunder. */
        private const val SAME_FRAME_NANOS = 1_000_000L

        /** Ljussvagaste stjärnor som någonsin visas (ungefär gränsen för blotta ögat). */
        const val MAX_LIMIT_MAG = 6.5f // katalogens gräns
        /**
         * Ljussvagaste stjärna som visas vid ett visst synfält.
         *
         * Medvetet snålt: appen ska visa det man faktiskt lägger märke till på himlen, inte ett
         * myller av prickar. I normalläget visas stjärnor till magnitud 4,0 (ca 500 på hela himlen,
         * några tiotal i bild). Zoomar man in kommer fler fram, som mest till magnitud 5,5.
         * Bara stjärnor med eget namn ritas över huvud taget: allt som syns ska gå att trycka på och
         * ge ett riktigt svar. Namngivna stjärnor som är hörn i en stjärnbildsfigur visas alltid.
         */
        fun limitingMagnitude(fovDeg: Float): Float {
            val zoomedIn = ((WIDE_FOV - fovDeg) / (WIDE_FOV - NARROW_FOV)).coerceIn(0f, 1f)
            return WIDE_LIMIT_MAG + (NARROW_LIMIT_MAG - WIDE_LIMIT_MAG) * zoomedIn
        }

        private const val WIDE_FOV = 50f
        private const val NARROW_FOV = 18f
        private const val WIDE_LIMIT_MAG = 4.0f
        private const val NARROW_LIMIT_MAG = 5.5f

        /** Planeternas storlek på skärmen räknas mot den här fasta ljusstyrkan (oberoende av zoom). */
        private const val PLANET_SIZE_REFERENCE_MAG = 6.5f
        private const val BASE_LINE_ALPHA = 0.30f
        private const val HIGHLIGHT_FADE_SECONDS = 0.5f
        private const val MAX_POINT_SIZE = 512f
        /** Hur starkt Vintergatan lyser: ett svagt band, som en mörk natt på landet. */
        private const val MILKY_WAY_STRENGTH = 0.32f

        private val GALAXY_TILT_COS = cos(Math.toRadians(35.0)).toFloat()
        private val GALAXY_TILT_SIN = sin(Math.toRadians(35.0)).toFloat()

        private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

        /** out = a · b för 3×3-matriser (radvisa). */
        internal fun multiply(a: FloatArray, b: FloatArray, out: FloatArray) {
            for (row in 0..2) for (col in 0..2) {
                out[row * 3 + col] = a[row * 3] * b[col] + a[row * 3 + 1] * b[3 + col] + a[row * 3 + 2] * b[6 + col]
            }
        }

        /** out = m · v */
        internal fun rotate(m: FloatArray, v: FloatArray, out: FloatArray) {
            out[0] = m[0] * v[0] + m[1] * v[1] + m[2] * v[2]
            out[1] = m[3] * v[0] + m[4] * v[1] + m[5] * v[2]
            out[2] = m[6] * v[0] + m[7] * v[1] + m[8] * v[2]
        }

        @Suppress("unused")
        private fun length(v: FloatArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    }
}
