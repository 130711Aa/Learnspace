package com.lernspace.app.ui.workspace.gesture

import androidx.ink.brush.InputToolType
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Lightweight, zero-live-latency stroke smoother executed once on pen-up (`onStrokesFinished`).
 *
 * Pipeline:
 * 1. Micro-jitter filtering: drops redundant points closer than `minStepWorld` while preserving endpoints.
 * 2. Corner preservation: detects sharp directional changes (e.g. 'V', 'A', '7') and anchors them.
 * 3. Centripetal Catmull-Rom spline: smoothly subdivides curved spans between corners while
 *    linearly interpolating pressure, tilt, orientation, and elapsedTimeMillis.
 */
object StrokeSmoother {

    private data class PointSample(
        val x: Float,
        val y: Float,
        val timeMillis: Long,
        val toolType: InputToolType,
        val pressure: Float,
        val tilt: Float,
        val orientation: Float
    )

    fun smoothStroke(stroke: Stroke, zoomScale: Float = 1f): Stroke {
        val inputs = stroke.inputs
        val count = inputs.size
        if (count < 4) return stroke

        val minStepWorld = (1.5f / zoomScale.coerceAtLeast(0.5f)).coerceIn(0.35f, 2.0f)
        val temp = StrokeInput()

        // 1. Extract & filter micro-jitter
        val filtered = ArrayList<PointSample>(count)
        inputs.populate(0, temp)
        filtered.add(
            PointSample(
                x = temp.x,
                y = temp.y,
                timeMillis = temp.elapsedTimeMillis,
                toolType = temp.toolType,
                pressure = temp.pressure,
                tilt = temp.tiltRadians,
                orientation = temp.orientationRadians
            )
        )

        var lastX = temp.x
        var lastY = temp.y

        for (i in 1 until count - 1) {
            inputs.populate(i, temp)
            val dist = hypot(temp.x - lastX, temp.y - lastY)
            if (dist >= minStepWorld) {
                filtered.add(
                    PointSample(
                        x = temp.x,
                        y = temp.y,
                        timeMillis = temp.elapsedTimeMillis,
                        toolType = temp.toolType,
                        pressure = temp.pressure,
                        tilt = temp.tiltRadians,
                        orientation = temp.orientationRadians
                    )
                )
                lastX = temp.x
                lastY = temp.y
            }
        }

        // Always keep exact endpoint
        inputs.populate(count - 1, temp)
        val endSample = PointSample(
            x = temp.x,
            y = temp.y,
            timeMillis = temp.elapsedTimeMillis,
            toolType = temp.toolType,
            pressure = temp.pressure,
            tilt = temp.tiltRadians,
            orientation = temp.orientationRadians
        )
        if (hypot(endSample.x - lastX, endSample.y - lastY) > 0.05f || filtered.size == 1) {
            filtered.add(endSample)
        } else {
            filtered[filtered.lastIndex] = endSample
        }

        if (filtered.size < 4) return stroke

        // 2. Detect sharp corners (preserve intentional angles)
        val isCorner = BooleanArray(filtered.size)
        isCorner[0] = true
        isCorner[filtered.lastIndex] = true
        for (i in 1 until filtered.lastIndex) {
            val prev = filtered[i - 1]
            val curr = filtered[i]
            val next = filtered[i + 1]
            val v1x = curr.x - prev.x
            val v1y = curr.y - prev.y
            val v2x = next.x - curr.x
            val v2y = next.y - curr.y
            val len1 = hypot(v1x, v1y)
            val len2 = hypot(v2x, v2y)
            if (len1 > 0.001f && len2 > 0.001f) {
                val cosTheta = (v1x * v2x + v1y * v2y) / (len1 * len2)
                // Angle sharper than ~105 degrees -> anchor corner
                if (cosTheta < -0.25f) {
                    isCorner[i] = true
                }
            }
        }

        // 3. Centripetal Catmull-Rom subdivision across non-corner spans
        val batch = MutableStrokeInputBatch()
        var lastAddedTime = -1L

        fun appendSample(s: PointSample) {
            val safeTime = if (s.timeMillis <= lastAddedTime) lastAddedTime + 1L else s.timeMillis
            lastAddedTime = safeTime
            batch.add(
                type = s.toolType,
                x = s.x,
                y = s.y,
                elapsedTimeMillis = safeTime,
                pressure = s.pressure,
                tiltRadians = s.tilt,
                orientationRadians = s.orientation
            )
        }

        appendSample(filtered[0])

        val subdivisions = 3
        for (i in 0 until filtered.lastIndex) {
            val p1 = filtered[i]
            val p2 = filtered[i + 1]

            // If either endpoint is a sharp corner or segment is tiny, keep crisp segment
            val segLen = hypot(p2.x - p1.x, p2.y - p1.y)
            if ((isCorner[i] && isCorner[i + 1]) || segLen < 0.5f) {
                appendSample(p2)
                continue
            }

            val p0 = if (i == 0 || isCorner[i]) p1 else filtered[i - 1]
            val p3 = if (i + 1 == filtered.lastIndex || isCorner[i + 1]) p2 else filtered[i + 2]

            for (step in 1 until subdivisions) {
                val t = step.toFloat() / subdivisions.toFloat()
                val interp = evalCentripetalCatmullRom(p0, p1, p2, p3, t)
                appendSample(interp)
            }
            appendSample(p2)
        }

        return Stroke(stroke.brush, batch)
    }

    private fun evalCentripetalCatmullRom(
        p0: PointSample,
        p1: PointSample,
        p2: PointSample,
        p3: PointSample,
        tNormalized: Float
    ): PointSample {
        val alpha = 0.5f
        val d01 = hypot(p1.x - p0.x, p1.y - p0.y).coerceAtLeast(0.001f).pow(alpha)
        val d12 = hypot(p2.x - p1.x, p2.y - p1.y).coerceAtLeast(0.001f).pow(alpha)
        val d23 = hypot(p3.x - p2.x, p3.y - p2.y).coerceAtLeast(0.001f).pow(alpha)

        val t0 = 0f
        val t1 = t0 + d01
        val t2 = t1 + d12
        val t3 = t2 + d23
        val t = t1 + (t2 - t1) * tNormalized

        fun interpCoord(c0: Float, c1: Float, c2: Float, c3: Float): Float {
            val a1 = ((t1 - t) / (t1 - t0)) * c0 + ((t - t0) / (t1 - t0)) * c1
            val a2 = ((t2 - t) / (t2 - t1)) * c1 + ((t - t1) / (t2 - t1)) * c2
            val a3 = ((t3 - t) / (t3 - t2)) * c2 + ((t - t2) / (t3 - t2)) * c3
            val b1 = ((t2 - t) / (t2 - t0)) * a1 + ((t - t0) / (t2 - t0)) * a2
            val b2 = ((t3 - t) / (t3 - t1)) * a2 + ((t - t1) / (t3 - t1)) * a3
            return ((t2 - t) / (t2 - t1)) * b1 + ((t - t1) / (t2 - t1)) * b2
        }

        val x = interpCoord(p0.x, p1.x, p2.x, p3.x)
        val y = interpCoord(p0.y, p1.y, p2.y, p3.y)
        val time = p1.timeMillis + ((p2.timeMillis - p1.timeMillis) * tNormalized).toLong()
        val pressure = if (p1.pressure >= 0f && p2.pressure >= 0f) {
            p1.pressure + (p2.pressure - p1.pressure) * tNormalized
        } else {
            p1.pressure
        }
        val tilt = if (p1.tilt >= 0f && p2.tilt >= 0f) {
            p1.tilt + (p2.tilt - p1.tilt) * tNormalized
        } else {
            p1.tilt
        }
        val orientation = p1.orientation

        return PointSample(
            x = x,
            y = y,
            timeMillis = time,
            toolType = p1.toolType,
            pressure = pressure,
            tilt = tilt,
            orientation = orientation
        )
    }
}
