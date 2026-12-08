package com.github.kr328.clash.design.earth

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/**
 * Hardware-accelerated OpenGL ES 2.0 3D Satellite Earth Renderer.
 * Auto-frames the complete 3D sphere cleanly inside portrait phone screens,
 * adapting camera zoom to route distance so both origin and exit stay visible
 * even across trans-Pacific / trans-Eurasian routes.
 */
class EarthGLRenderer(
    private val context: Context,
    private val onAnchorsUpdated: (() -> Unit)? = null,
) : GLSurfaceView.Renderer {

    @Volatile var isDark: Boolean = true
    @Volatile var isRunning: Boolean = false
    @Volatile var sheetExpanded: Boolean = true

    @Volatile private var originLocation: EarthLocation = EarthGeoCatalog.LOCAL_ORIGIN
    @Volatile private var exitLocation: EarthLocation = EarthGeoCatalog.DEFAULT_EXIT
    @Volatile private var pins: List<EarthPin> = emptyList()

    data class ProjectedPin(val pin: EarthPin, val x: Float, val y: Float)
    data class ScreenAnchor(
        val label: String,
        val x: Float,
        val y: Float,
        val visible: Boolean,
        val isExit: Boolean,
    )

    @Volatile var projectedPins: List<ProjectedPin> = emptyList()
    @Volatile var originAnchor: ScreenAnchor? = null
    @Volatile var exitAnchor: ScreenAnchor? = null

    private val camLock = Any()
    private var camLon = 118f
    private var camLat = 24f
    private var targetLon = 118f
    private var targetLat = 24f
    private var velLon = 0f
    private var velLat = 0f
    private var zoom = 1.0f
    private var targetZoom = 1.0f
    private var isDragging = false
    private var currentDarkFactor = 1f
    private var currentNdcOffsetY = 0.24f

    private var viewportWidth = 1
    private var viewportHeight = 1
    private var aspectRatio = 0.5f
    private val fovYDeg = 36f
    private val tanHalfFovY = tan(Math.toRadians((fovYDeg / 2f).toDouble())).toFloat()
    private var startTimeNs = System.nanoTime()

    private var earthProgram = 0
    private var atmoProgram = 0
    private var arcProgram = 0
    private var pointProgram = 0
    private var texDayId = 0
    private var texNightId = 0

    private lateinit var sphereVertexBuffer: FloatBuffer
    private lateinit var sphereIndexBuffer: ShortBuffer
    private var sphereIndexCount = 0

    // Interleaved arc vertex: x, y, z, t (0..1)
    private val arcMaxPoints = 72
    private val arcBuffer: FloatBuffer = ByteBuffer.allocateDirect(arcMaxPoints * 4 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val pointBuffer: FloatBuffer = ByteBuffer.allocateDirect(128 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    fun updateRoute(
        origin: EarthLocation,
        exit: EarthLocation,
        allPins: List<EarthPin>,
        flyToRoute: Boolean,
    ) {
        originLocation = origin
        exitLocation = exit
        pins = allPins
        if (flyToRoute) {
            val (lon, lat) = EarthGeoCatalog.midpointLonLat(origin, exit, 0.52f)
            val omega = EarthGeoCatalog.angularDistanceRad(origin, exit)
            // Short routes zoom in softly on East Asia; long trans-oceanic routes pull out to full round globe
            val autoZoom = when {
                omega < 0.35f -> 1.24f
                omega < 0.75f -> 1.12f
                omega < 1.35f -> 1.00f
                else -> 0.94f
            }
            synchronized(camLock) {
                targetLon = lon
                targetLat = lat
                targetZoom = autoZoom
                velLon = 0f
                velLat = 0f
            }
        }
    }

    fun onDragStart() {
        synchronized(camLock) {
            isDragging = true
            velLon = 0f
            velLat = 0f
        }
    }

    fun onDragDelta(dxPx: Float, dyPx: Float) {
        synchronized(camLock) {
            val scale = 0.25f / zoom
            camLon -= dxPx * scale
            camLat = (camLat + dyPx * scale).coerceIn(-68f, 68f)
            targetLon = camLon
            targetLat = camLat
            velLon = -dxPx * scale * 0.45f
            velLat = dyPx * scale * 0.45f
        }
    }

    fun onDragEnd() {
        synchronized(camLock) {
            isDragging = false
        }
    }

    fun onScale(factor: Float) {
        synchronized(camLock) {
            targetZoom = (targetZoom * factor).coerceIn(0.85f, 2.25f)
        }
    }

    fun hitTestPin(x: Float, y: Float, maxRadiusPx: Float): EarthPin? {
        var best: EarthPin? = null
        var bestDist = maxRadiusPx
        for (p in projectedPins) {
            val d = hypot(p.x - x, p.y - y)
            if (d < bestDist) {
                bestDist = d
                best = p.pin
            }
        }
        return best
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        buildSphereGeometry(stacks = 64, slices = 96)
        earthProgram = createProgram(EARTH_VERT, EARTH_FRAG)
        atmoProgram = createProgram(ATMO_VERT, ATMO_FRAG)
        arcProgram = createProgram(ARC_VERT, ARC_FRAG)
        pointProgram = createProgram(POINT_VERT, POINT_FRAG)

        texDayId = loadAssetTexture("earth/earth_day.jpg")
        texNightId = loadAssetTexture("earth/earth_night.jpg")
        currentDarkFactor = if (isDark) 1f else 0f
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        aspectRatio = viewportWidth.toFloat() / viewportHeight.toFloat()
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        Matrix.perspectiveM(projMatrix, 0, fovYDeg, aspectRatio, 0.5f, 40f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val elapsedSec = (System.nanoTime() - startTimeNs) / 1_000_000_000f

        val desiredDark = if (isDark) 1f else 0f
        currentDarkFactor += (desiredDark - currentDarkFactor) * 0.08f

        val desiredNdcOffsetY = if (sheetExpanded) 0.25f else 0.08f
        currentNdcOffsetY += (desiredNdcOffsetY - currentNdcOffsetY) * 0.10f

        val activeLon: Float
        val activeLat: Float
        val activeZoom: Float
        synchronized(camLock) {
            if (!isDragging) {
                if (abs(velLon) > 0.01f || abs(velLat) > 0.01f) {
                    camLon += velLon
                    camLat = (camLat + velLat).coerceIn(-68f, 68f)
                    targetLon = camLon
                    targetLat = camLat
                    velLon *= 0.92f
                    velLat *= 0.92f
                } else {
                    var dLon = targetLon - camLon
                    while (dLon > 180f) dLon -= 360f
                    while (dLon < -180f) dLon += 360f
                    camLon += dLon * 0.075f
                    camLat += (targetLat - camLat) * 0.075f
                }
            }
            zoom += (targetZoom - zoom) * 0.09f
            activeLon = camLon
            activeLat = camLat
            activeZoom = zoom
        }

        // Clear sky / deep space background
        val bgR = lerp(0.84f, 0.016f, currentDarkFactor)
        val bgG = lerp(0.90f, 0.028f, currentDarkFactor)
        val bgB = lerp(0.97f, 0.068f, currentDarkFactor)
        GLES20.glClearColor(bgR, bgG, bgB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Exact frustum distance so the FULL sphere + atmosphere fits inside narrow phone width
        val limitingTan = tanHalfFovY * min(aspectRatio, 1f)
        val fullSphereDist = (1.16f / limitingTan).coerceIn(3.6f, 11.5f)
        val camDist = fullSphereDist / activeZoom
        val visibleHalfHeight = camDist * tanHalfFovY
        val lookY = -currentNdcOffsetY * visibleHalfHeight

        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, lookY, camDist,
            0f, lookY, 0f,
            0f, 1f, 0f
        )

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, activeLat, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -activeLon, 0f, 1f, 0f)

        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)

        drawEarthSphere()
        drawAtmosphereShell()

        val origin = originLocation
        val exit = exitLocation
        drawGradientGeodesicArc(origin, exit, elapsedSec)
        drawBeaconsAndProject(origin, exit, camDist, elapsedSec)

        onAnchorsUpdated?.invoke()
    }

    private fun drawEarthSphere() {
        GLES20.glUseProgram(earthProgram)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(earthProgram, "uMvp"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(earthProgram, "uMv"), 1, false, tempMatrix, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(earthProgram, "uDarkFactor"), currentDarkFactor)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texDayId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(earthProgram, "uTexDay"), 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texNightId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(earthProgram, "uTexNight"), 1)

        bindSphereAttributes(earthProgram)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, sphereIndexCount, GLES20.GL_UNSIGNED_SHORT, sphereIndexBuffer)
        unbindSphereAttributes(earthProgram)
    }

    private fun drawAtmosphereShell() {
        GLES20.glUseProgram(atmoProgram)
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_FRONT)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        val scaledMvp = FloatArray(16)
        val scaledMv = FloatArray(16)
        val scaleM = FloatArray(16)
        Matrix.setIdentityM(scaleM, 0)
        Matrix.scaleM(scaleM, 0, 1.08f, 1.08f, 1.08f)
        Matrix.multiplyMM(scaledMv, 0, tempMatrix, 0, scaleM, 0)
        Matrix.multiplyMM(scaledMvp, 0, projMatrix, 0, scaledMv, 0)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(atmoProgram, "uMvp"), 1, false, scaledMvp, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(atmoProgram, "uMv"), 1, false, scaledMv, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(atmoProgram, "uDarkFactor"), currentDarkFactor)

        bindSphereAttributes(atmoProgram, includeUv = false)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, sphereIndexCount, GLES20.GL_UNSIGNED_SHORT, sphereIndexBuffer)
        unbindSphereAttributes(atmoProgram, includeUv = false)

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(true)
    }

    private fun drawGradientGeodesicArc(
        from: EarthLocation,
        to: EarthLocation,
        elapsedSec: Float,
    ) {
        val v0 = EarthGeoCatalog.latLonToUnitVec(from.lat, from.lon)
        val v1 = EarthGeoCatalog.latLonToUnitVec(to.lat, to.lon)
        val dot = (v0[0] * v1[0] + v0[1] * v1[1] + v0[2] * v1[2]).coerceIn(-1f, 1f)
        val omega = acos(dot)
        val steps = arcMaxPoints - 1
        // Dramatic orbital arch for long trans-oceanic hops
        val maxLift = (omega * 0.22f).coerceIn(0.08f, 0.42f)

        arcBuffer.position(0)
        val p1Prog = (elapsedSec * 0.38f) % 1f
        val p2Prog = (elapsedSec * 0.38f + 0.5f) % 1f
        val p1Idx = (p1Prog * steps).toInt().coerceIn(0, steps)
        val p2Idx = (p2Prog * steps).toInt().coerceIn(0, steps)
        var p1x = 0f; var p1y = 0f; var p1z = 0f
        var p2x = 0f; var p2y = 0f; var p2z = 0f

        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x: Float; val y: Float; val z: Float
            if (omega < 0.001f) {
                x = v0[0]; y = v0[1]; z = v0[2]
            } else {
                val sinOm = sin(omega)
                val s0 = sin((1f - t) * omega) / sinOm
                val s1 = sin(t * omega) / sinOm
                x = s0 * v0[0] + s1 * v1[0]
                y = s0 * v0[1] + s1 * v1[1]
                z = s0 * v0[2] + s1 * v1[2]
            }
            val lift = 1.012f + sin(PI.toFloat() * t) * maxLift
            val px = x * lift; val py = y * lift; val pz = z * lift
            arcBuffer.put(px).put(py).put(pz).put(t)
            if (i == p1Idx) { p1x = px; p1y = py; p1z = pz }
            if (i == p2Idx) { p2x = px; p2y = py; p2z = pz }
        }

        GLES20.glUseProgram(arcProgram)
        GLES20.glDepthMask(false)
        val aPos = GLES20.glGetAttribLocation(arcProgram, "aPos")
        val aT = GLES20.glGetAttribLocation(arcProgram, "aT")
        val uMvp = GLES20.glGetUniformLocation(arcProgram, "uMvp")
        val uAlpha = GLES20.glGetUniformLocation(arcProgram, "uAlpha")

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aT)

        val stride = 4 * 4
        arcBuffer.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, arcBuffer)
        arcBuffer.position(3)
        GLES20.glVertexAttribPointer(aT, 1, GLES20.GL_FLOAT, false, stride, arcBuffer)

        val baseAlpha = if (isRunning) 0.96f else 0.36f
        // Soft outer luminous glow
        GLES20.glLineWidth(8.5f)
        GLES20.glUniform1f(uAlpha, baseAlpha * 0.32f)
        GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, arcMaxPoints)

        // Bright gradient core
        GLES20.glLineWidth(3.4f)
        GLES20.glUniform1f(uAlpha, baseAlpha)
        GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, arcMaxPoints)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aT)

        // Two flowing luminous packets along the 3D arc
        if (isRunning) {
            drawSinglePoint(p1x, p1y, p1z, 24f, 1f, 1f, 1f, 0.98f, mode = 1f)
            drawSinglePoint(p1x, p1y, p1z, 46f, 0.22f, 0.78f, 1f, 0.50f, mode = 1f)
            drawSinglePoint(p2x, p2y, p2z, 20f, 1f, 1f, 1f, 0.90f, mode = 1f)
            drawSinglePoint(p2x, p2y, p2z, 38f, 0.20f, 0.85f, 0.78f, 0.42f, mode = 1f)
        }
        GLES20.glDepthMask(true)
    }

    private fun projectWorldToScreen(x: Float, y: Float, z: Float, camDist: Float): Triple<Float, Float, Boolean> {
        val inVec = floatArrayOf(x, y, z, 1f)
        val mvVec = FloatArray(4)
        val clipVec = FloatArray(4)
        Matrix.multiplyMV(mvVec, 0, tempMatrix, 0, inVec, 0)
        // Front hemisphere check (sphere center is at view Z = -camDist)
        val visible = mvVec[2] > -camDist + 0.05f
        Matrix.multiplyMV(clipVec, 0, mvpMatrix, 0, inVec, 0)
        if (!visible || clipVec[3] <= 0.001f) return Triple(0f, 0f, false)
        val sx = (clipVec[0] / clipVec[3] * 0.5f + 0.5f) * viewportWidth
        val sy = (0.5f - clipVec[1] / clipVec[3] * 0.5f) * viewportHeight
        return Triple(sx, sy, true)
    }

    private fun drawBeaconsAndProject(
        origin: EarthLocation,
        exit: EarthLocation,
        camDist: Float,
        elapsedSec: Float,
    ) {
        GLES20.glDepthMask(false)

        // Origin beacon (Teal-White)
        val ov = EarthGeoCatalog.latLonToUnitVec(origin.lat, origin.lon)
        val ox = ov[0] * 1.015f; val oy = ov[1] * 1.015f; val oz = ov[2] * 1.015f
        drawSinglePoint(ox, oy, oz, 22f, 0.20f, 0.85f, 0.75f, 0.98f, mode = 0f)
        drawSinglePoint(ox, oy, oz, 38f, 0.20f, 0.85f, 0.75f, 0.40f, mode = 1f)
        val (osx, osy, ovis) = projectWorldToScreen(ox, oy, oz, camDist)
        originAnchor = ScreenAnchor(origin.city, osx, osy, ovis, isExit = false)

        // Active exit pulsing Apple Blue beacon
        val pulse = (sin(elapsedSec * 3.6f) + 1f) * 0.5f
        val ev = EarthGeoCatalog.latLonToUnitVec(exit.lat, exit.lon)
        val ex = ev[0] * 1.016f; val ey = ev[1] * 1.016f; val ez = ev[2] * 1.016f
        val er = if (isRunning) 0.04f else 0.55f
        val eg = if (isRunning) 0.55f else 0.58f
        val eb = if (isRunning) 1.0f else 0.65f
        drawSinglePoint(ex, ey, ez, 46f + pulse * 26f, er, eg, eb, 0.38f * (1f - pulse * 0.5f), mode = 1f)
        drawSinglePoint(ex, ey, ez, 24f, er, eg, eb, 1f, mode = 0f)
        val (esx, esy, evis) = projectWorldToScreen(ex, ey, ez, camDist)
        exitAnchor = ScreenAnchor("${exit.flag} ${exit.city}", esx, esy, evis, isExit = true)

        // Other city beacons for direct tap selection
        val currentPins = pins
        val nextProjected = ArrayList<ProjectedPin>(currentPins.size)
        for (pin in currentPins) {
            val v = EarthGeoCatalog.latLonToUnitVec(pin.location.lat, pin.location.lon)
            val px = v[0] * 1.014f; val py = v[1] * 1.014f; val pz = v[2] * 1.014f
            val (sx, sy, vis) = projectWorldToScreen(px, py, pz, camDist)
            if (vis) {
                nextProjected.add(ProjectedPin(pin, sx, sy))
            }
            if (!pin.isSelected) {
                drawSinglePoint(
                    px, py, pz,
                    14f,
                    if (isDark) 0.85f else 0.12f,
                    if (isDark) 0.92f else 0.22f,
                    if (isDark) 1.0f else 0.38f,
                    0.75f,
                    mode = 0f
                )
            }
        }
        projectedPins = nextProjected
        GLES20.glDepthMask(true)
    }

    private fun drawSinglePoint(
        x: Float, y: Float, z: Float,
        sizePx: Float,
        r: Float, g: Float, b: Float, a: Float,
        mode: Float,
    ) {
        pointBuffer.position(0)
        pointBuffer.put(x).put(y).put(z)
        pointBuffer.position(0)

        GLES20.glUseProgram(pointProgram)
        val aPos = GLES20.glGetAttribLocation(pointProgram, "aPos")
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pointProgram, "uMvp"), 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pointProgram, "uSize"), sizePx)
        GLES20.glUniform4f(GLES20.glGetUniformLocation(pointProgram, "uColor"), r, g, b, a)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(pointProgram, "uSoftGlow"), mode)

        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, pointBuffer)
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, 1)
        GLES20.glDisableVertexAttribArray(aPos)
    }

    private fun buildSphereGeometry(stacks: Int, slices: Int) {
        val vertexCount = (stacks + 1) * (slices + 1)
        val vertices = FloatArray(vertexCount * 8)
        var vi = 0
        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val lat = (0.5f - v) * PI.toFloat()
            val sinLat = sin(lat)
            val cosLat = cos(lat)
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val lon = (u - 0.5f) * 2f * PI.toFloat()
                val x = cosLat * sin(lon)
                val y = sinLat
                val z = cosLat * cos(lon)

                vertices[vi++] = x; vertices[vi++] = y; vertices[vi++] = z
                vertices[vi++] = x; vertices[vi++] = y; vertices[vi++] = z
                vertices[vi++] = u; vertices[vi++] = v
            }
        }

        val indices = ShortArray(stacks * slices * 6)
        var ii = 0
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = c
                indices[ii++] = a; indices[ii++] = c; indices[ii++] = d
            }
        }

        sphereIndexCount = indices.size
        sphereVertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(vertices); position(0) }
        sphereIndexBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(indices); position(0) }
    }

    private fun bindSphereAttributes(program: Int, includeUv: Boolean = true) {
        val strideBytes = 8 * 4
        val aPos = GLES20.glGetAttribLocation(program, "aPos")
        val aNormal = GLES20.glGetAttribLocation(program, "aNormal")

        sphereVertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, strideBytes, sphereVertexBuffer)

        if (aNormal >= 0) {
            sphereVertexBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aNormal)
            GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, strideBytes, sphereVertexBuffer)
        }
        if (includeUv) {
            val aUv = GLES20.glGetAttribLocation(program, "aUv")
            if (aUv >= 0) {
                sphereVertexBuffer.position(6)
                GLES20.glEnableVertexAttribArray(aUv)
                GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, strideBytes, sphereVertexBuffer)
            }
        }
    }

    private fun unbindSphereAttributes(program: Int, includeUv: Boolean = true) {
        GLES20.glDisableVertexAttribArray(GLES20.glGetAttribLocation(program, "aPos"))
        val aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        if (aNormal >= 0) GLES20.glDisableVertexAttribArray(aNormal)
        if (includeUv) {
            val aUv = GLES20.glGetAttribLocation(program, "aUv")
            if (aUv >= 0) GLES20.glDisableVertexAttribArray(aUv)
        }
    }

    private fun loadAssetTexture(assetPath: String): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        context.assets.open(assetPath).use { stream ->
            val bitmap = BitmapFactory.decodeStream(stream)
            if (bitmap != null) {
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
                GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
                bitmap.recycle()
            }
        }
        return texId
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    companion object {
        private const val EARTH_VERT = """
            uniform mat4 uMvp;
            uniform mat4 uMv;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            varying vec2 vUv;
            varying vec3 vNormalView;
            varying vec3 vPosView;
            void main() {
                vUv = aUv;
                vNormalView = normalize((uMv * vec4(aNormal, 0.0)).xyz);
                vPosView = (uMv * vec4(aPos, 1.0)).xyz;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val EARTH_FRAG = """
            precision mediump float;
            uniform sampler2D uTexDay;
            uniform sampler2D uTexNight;
            uniform float uDarkFactor;
            varying vec2 vUv;
            varying vec3 vNormalView;
            varying vec3 vPosView;
            void main() {
                vec3 N = normalize(vNormalView);
                vec3 V = normalize(-vPosView);
                vec3 L = normalize(vec3(-0.35, 0.42, 0.84));
                float diff = max(dot(N, L), 0.0);
                float ndotv = max(dot(N, V), 0.0);
                float fresnel = pow(1.0 - ndotv, 2.6);

                vec3 dayTex = texture2D(uTexDay, vUv).rgb;
                vec3 nightTex = texture2D(uTexNight, vUv).rgb;

                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * 0.18;
                vec3 dayLit = dayTex * (0.36 + 0.70 * diff) + vec3(0.75, 0.88, 1.0) * spec;
                dayLit += vec3(0.40, 0.72, 1.0) * fresnel * 0.56;

                vec3 baseNight = dayTex * vec3(0.11, 0.17, 0.29) * (0.48 + 0.52 * diff);
                vec3 cityGlow = pow(nightTex, vec3(0.82)) * vec3(1.55, 1.28, 0.94);
                vec3 nightLit = baseNight + cityGlow + vec3(0.18, 0.62, 1.0) * fresnel * 0.72;

                vec3 color = mix(dayLit, nightLit, uDarkFactor);
                gl_FragColor = vec4(color, 1.0);
            }
        """

        private const val ATMO_VERT = """
            uniform mat4 uMvp;
            uniform mat4 uMv;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying vec3 vNormalView;
            varying vec3 vPosView;
            void main() {
                vNormalView = normalize((uMv * vec4(aNormal, 0.0)).xyz);
                vPosView = (uMv * vec4(aPos, 1.0)).xyz;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val ATMO_FRAG = """
            precision mediump float;
            uniform float uDarkFactor;
            varying vec3 vNormalView;
            varying vec3 vPosView;
            void main() {
                vec3 N = normalize(vNormalView);
                vec3 V = normalize(-vPosView);
                float rim = pow(clamp(0.66 + dot(N, V), 0.0, 1.0), 3.4);
                vec3 dayAtmo = vec3(0.35, 0.68, 1.0);
                vec3 nightAtmo = vec3(0.16, 0.60, 1.0);
                vec3 c = mix(dayAtmo, nightAtmo, uDarkFactor);
                gl_FragColor = vec4(c, rim * mix(0.45, 0.68, uDarkFactor));
            }
        """

        private const val ARC_VERT = """
            uniform mat4 uMvp;
            attribute vec3 aPos;
            attribute float aT;
            varying float vT;
            void main() {
                vT = aT;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val ARC_FRAG = """
            precision mediump float;
            uniform float uAlpha;
            varying float vT;
            void main() {
                vec3 startCol = vec3(0.20, 0.88, 0.76);
                vec3 apexCol  = vec3(0.58, 0.88, 1.00);
                vec3 endCol   = vec3(0.06, 0.54, 1.00);
                vec3 col = vT < 0.5
                    ? mix(startCol, apexCol, vT * 2.0)
                    : mix(apexCol, endCol, (vT - 0.5) * 2.0);
                gl_FragColor = vec4(col, uAlpha);
            }
        """

        private const val POINT_VERT = """
            uniform mat4 uMvp;
            uniform float uSize;
            attribute vec3 aPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 1.0);
                gl_PointSize = uSize;
            }
        """

        private const val POINT_FRAG = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uSoftGlow;
            void main() {
                vec2 d = gl_PointCoord - vec2(0.5);
                float dist = length(d);
                if (dist > 0.5) discard;
                if (uSoftGlow > 0.5) {
                    float alpha = pow(1.0 - dist * 2.0, 2.0) * uColor.a;
                    gl_FragColor = vec4(uColor.rgb, alpha);
                } else {
                    float core = smoothstep(0.5, 0.36, dist);
                    float ring = smoothstep(0.32, 0.44, dist) * (1.0 - smoothstep(0.44, 0.5, dist));
                    vec3 col = mix(uColor.rgb, vec3(1.0), ring * 0.85);
                    gl_FragColor = vec4(col, core * uColor.a);
                }
            }
        """
    }
}
