package com.lernspace.app.ui.workspace.shape

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.lernspace.app.ui.workspace.model.ConnectorEndpoint
import com.lernspace.app.ui.workspace.model.ConnectorLineType
import com.lernspace.app.ui.workspace.model.GeometricShapeType
import com.lernspace.app.ui.workspace.model.ImageElement
import com.lernspace.app.ui.workspace.model.ShapeAnchorPoint
import com.lernspace.app.ui.workspace.model.TextBoxElement
import kotlin.math.*

object ShapeRecognizer {

    /**
     * Creates an AndroidX Ink [Stroke] from an ordered list of [Offset] coordinates.
     */
    fun createStrokeFromPoints(points: List<Offset>, brush: Brush): Stroke {
        require(points.size >= 2) { "Need at least 2 points to create a stroke" }
        val batch = MutableStrokeInputBatch()
        points.forEachIndexed { i, pt ->
            val input = StrokeInput()
            input.update(
                x = pt.x,
                y = pt.y,
                elapsedTimeMillis = (i * 12).toLong(),
                toolType = InputToolType.STYLUS,
                strokeUnitLengthCm = 0.0026f,
                pressure = 0.5f
            )
            batch.add(input)
        }
        return Stroke(brush, batch)
    }

    /**
     * Translates an existing [Stroke] by (dx, dy), preserving all pressure and timing attributes.
     */
    fun translateStroke(stroke: Stroke, dx: Float, dy: Float): Stroke {
        val oldInputs = stroke.inputs
        val newBatch = MutableStrokeInputBatch()
        val temp = StrokeInput()
        val updated = StrokeInput()
        for (i in 0 until oldInputs.size) {
            oldInputs.populate(i, temp)
            updated.update(
                x = temp.x + dx,
                y = temp.y + dy,
                elapsedTimeMillis = temp.elapsedTimeMillis,
                toolType = temp.toolType,
                strokeUnitLengthCm = temp.strokeUnitLengthCm,
                pressure = temp.pressure,
                tiltRadians = temp.tiltRadians,
                orientationRadians = temp.orientationRadians
            )
            newBatch.add(updated)
        }
        return Stroke(stroke.brush, newBatch)
    }

    /**
     * Changes the color and/or size of an existing [Stroke], preserving all points, pressure, and timing.
     */
    fun recolorStroke(stroke: Stroke, newColor: androidx.compose.ui.graphics.Color): Stroke {
        val newBrush = Brush.createWithComposeColor(
            family = stroke.brush.family,
            color = newColor,
            size = stroke.brush.size,
            epsilon = stroke.brush.epsilon
        )
        return Stroke(newBrush, stroke.inputs)
    }

    /**
     * Scales an existing [Stroke] around a center origin [pivot], preserving pressure and timing.
     */
    fun scaleStroke(stroke: Stroke, scaleFactor: Float, pivot: Offset, scaleBrushSize: Boolean = true): Stroke {
        val oldInputs = stroke.inputs
        val newBatch = MutableStrokeInputBatch()
        val temp = StrokeInput()
        val updated = StrokeInput()
        for (i in 0 until oldInputs.size) {
            oldInputs.populate(i, temp)
            val newX = pivot.x + (temp.x - pivot.x) * scaleFactor
            val newY = pivot.y + (temp.y - pivot.y) * scaleFactor
            updated.update(
                x = newX,
                y = newY,
                elapsedTimeMillis = temp.elapsedTimeMillis,
                toolType = temp.toolType,
                strokeUnitLengthCm = temp.strokeUnitLengthCm,
                pressure = temp.pressure,
                tiltRadians = temp.tiltRadians,
                orientationRadians = temp.orientationRadians
            )
            newBatch.add(updated)
        }
        val newBrush = Brush.createWithColorIntArgb(
            family = stroke.brush.family,
            colorIntArgb = stroke.brush.colorIntArgb,
            size = if (scaleBrushSize) (stroke.brush.size * scaleFactor).coerceIn(1f, 100f) else stroke.brush.size,
            epsilon = stroke.brush.epsilon
        )
        return Stroke(newBrush, newBatch)
    }

    /**
     * Rotates a 2D point around [pivot] by [angleRad] radians.
     */
    fun rotatePoint(point: Offset, angleRad: Float, pivot: Offset): Offset {
        val cosA = cos(angleRad)
        val sinA = sin(angleRad)
        val dx = point.x - pivot.x
        val dy = point.y - pivot.y
        return Offset(
            x = pivot.x + dx * cosA - dy * sinA,
            y = pivot.y + dx * sinA + dy * cosA
        )
    }

    /**
     * Rotates an existing [Stroke] around [pivot] by [angleRad] radians, preserving pressure and timing.
     */
    fun rotateStroke(stroke: Stroke, angleRad: Float, pivot: Offset): Stroke {
        val cosA = cos(angleRad)
        val sinA = sin(angleRad)
        val oldInputs = stroke.inputs
        val newBatch = MutableStrokeInputBatch()
        val temp = StrokeInput()
        val updated = StrokeInput()
        for (i in 0 until oldInputs.size) {
            oldInputs.populate(i, temp)
            val dx = temp.x - pivot.x
            val dy = temp.y - pivot.y
            val newX = pivot.x + dx * cosA - dy * sinA
            val newY = pivot.y + dx * sinA + dy * cosA
            updated.update(
                x = newX,
                y = newY,
                elapsedTimeMillis = temp.elapsedTimeMillis,
                toolType = temp.toolType,
                strokeUnitLengthCm = temp.strokeUnitLengthCm,
                pressure = temp.pressure,
                tiltRadians = temp.tiltRadians,
                orientationRadians = temp.orientationRadians
            )
            newBatch.add(updated)
        }
        return Stroke(stroke.brush, newBatch)
    }

    /**
     * Auto-straightens a highlighter stroke into a crisp line if its points stay within 8%
     * perpendicular deviation of the start-to-end segment (with gentle 4-degree H/V snapping).
     */
    fun straightenHighlighterIfNearLine(stroke: Stroke): Stroke {
        val inputs = stroke.inputs
        val count = inputs.size
        if (count < 4) return stroke
        val temp = StrokeInput()
        inputs.populate(0, temp)
        val start = Offset(temp.x, temp.y)
        inputs.populate(count - 1, temp)
        val end = Offset(temp.x, temp.y)
        val dx = end.x - start.x
        val dy = end.y - start.y
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (len < 48f) return stroke

        var maxDev = 0f
        for (i in 1 until count - 1) {
            inputs.populate(i, temp)
            val dev = perpendicularDistance(Offset(temp.x, temp.y), start, end)
            if (dev > maxDev) maxDev = dev
        }
        if (maxDev / len > 0.08f) return stroke

        // Gentle horizontal/vertical snap within 4 degrees
        val tan4 = 0.07f
        val snappedEnd = when {
            kotlin.math.abs(dy) < kotlin.math.abs(dx) * tan4 -> Offset(end.x, start.y)
            kotlin.math.abs(dx) < kotlin.math.abs(dy) * tan4 -> Offset(start.x, end.y)
            else -> end
        }
        return generateGeometricShape(
            type = GeometricShapeType.LINE,
            start = start,
            end = snappedEnd,
            brush = stroke.brush
        )
    }

    /**
     * Extracts a list of Offset points from an AndroidX Ink Stroke.
     */
    fun extractPoints(stroke: Stroke): List<Offset> {
        val inputs = stroke.inputs
        val list = ArrayList<Offset>(inputs.size)
        val temp = StrokeInput()
        for (i in 0 until inputs.size) {
            inputs.populate(i, temp)
            list.add(Offset(temp.x, temp.y))
        }
        return list
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GEOMETRIC ALGORITHMS: Douglas-Peucker & Shoelace Area
    // ─────────────────────────────────────────────────────────────────────────

    private fun perpendicularDistance(pt: Offset, lineStart: Offset, lineEnd: Offset): Float {
        val dx = lineEnd.x - lineStart.x
        val dy = lineEnd.y - lineStart.y
        val lineLengthSq = dx * dx + dy * dy
        if (lineLengthSq == 0f) return (pt - lineStart).getDistance()
        val num = abs(dy * pt.x - dx * pt.y + lineEnd.x * lineStart.y - lineEnd.y * lineStart.x)
        return num / sqrt(lineLengthSq)
    }

    fun douglasPeucker(points: List<Offset>, epsilon: Float): List<Offset> {
        if (points.size < 3) return points

        var maxDist = 0f
        var maxIndex = 0
        val start = points.first()
        val end = points.last()

        for (i in 1 until points.size - 1) {
            val dist = perpendicularDistance(points[i], start, end)
            if (dist > maxDist) {
                maxDist = dist
                maxIndex = i
            }
        }

        return if (maxDist > epsilon) {
            val left = douglasPeucker(points.subList(0, maxIndex + 1), epsilon)
            val right = douglasPeucker(points.subList(maxIndex, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(start, end)
        }
    }

    fun computePolygonArea(points: List<Offset>): Float {
        if (points.size < 3) return 0f
        var sum = 0f
        for (i in points.indices) {
            val j = (i + 1) % points.size
            sum += points[i].x * points[j].y - points[j].x * points[i].y
        }
        return abs(sum) / 2f
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SHAPE SAMPLING UTILITIES
    // ─────────────────────────────────────────────────────────────────────────

    fun sampleLine(p1: Offset, p2: Offset, numPoints: Int = 14): List<Offset> {
        val points = mutableListOf<Offset>()
        for (i in 0 until numPoints) {
            val t = i.toFloat() / (numPoints - 1)
            points.add(Offset(p1.x + (p2.x - p1.x) * t, p1.y + (p2.y - p1.y) * t))
        }
        return points
    }

    /**
     * Samples closed polygon vertices (e.g. Rectangle, Triangle) with zero-velocity corner dwell knots.
     * This eliminates spline rounding at vertices, ensuring all corners are 100% sharp and identical.
     */
    fun samplePolygon(vertices: List<Offset>, pointsPerEdge: Int = 16): List<Offset> {
        if (vertices.size < 3) return vertices
        val points = mutableListOf<Offset>()
        val n = vertices.size

        for (i in 0 until n) {
            val vStart = vertices[i]
            val vEnd = vertices[(i + 1) % n]

            // Two identical points at the corner vertex: creates a zero-velocity knot that forces a crisp, sharp corner
            points.add(vStart)
            points.add(vStart)

            for (step in 1 until pointsPerEdge) {
                val t = step.toFloat() / pointsPerEdge
                points.add(
                    Offset(
                        vStart.x + (vEnd.x - vStart.x) * t,
                        vStart.y + (vEnd.y - vStart.y) * t
                    )
                )
            }
        }

        // Close cleanly at the starting vertex with matching zero-velocity knot
        val v0 = vertices[0]
        points.add(v0)
        points.add(v0)

        // Slight overlap along first edge so the stroke start and end blend invisibly
        val v1 = vertices[1]
        val smallT = 1f / pointsPerEdge
        points.add(Offset(v0.x + (v1.x - v0.x) * smallT, v0.y + (v1.y - v0.y) * smallT))

        return points
    }

    fun sampleRectangle(minX: Float, minY: Float, maxX: Float, maxY: Float, pointsPerEdge: Int = 16): List<Offset> {
        return samplePolygon(
            listOf(
                Offset(minX, minY),
                Offset(maxX, minY),
                Offset(maxX, maxY),
                Offset(minX, maxY)
            ),
            pointsPerEdge = pointsPerEdge
        )
    }

    fun sampleCircle(cx: Float, cy: Float, rx: Float, ry: Float, numPoints: Int = 48): List<Offset> {
        val points = mutableListOf<Offset>()
        for (i in 0..numPoints) {
            val angle = (i.toFloat() / numPoints) * 2f * Math.PI.toFloat()
            points.add(Offset(cx + rx * cos(angle), cy + ry * sin(angle)))
        }
        return points
    }

    fun sampleTriangle(p1: Offset, p2: Offset, p3: Offset, pointsPerEdge: Int = 16): List<Offset> {
        return samplePolygon(
            listOf(p1, p2, p3),
            pointsPerEdge = pointsPerEdge
        )
    }

    fun sampleArrow(start: Offset, end: Offset): List<Offset> {
        val points = mutableListOf<Offset>()
        points.addAll(sampleLine(start, end, 12))

        val dx = end.x - start.x
        val dy = end.y - start.y
        val angle = atan2(dy, dx)
        val headLength = minOf(36f, hypot(dx, dy) * 0.35f)
        val headAngle = Math.toRadians(30.0).toFloat()

        val leftArm = Offset(
            end.x - headLength * cos(angle - headAngle),
            end.y - headLength * sin(angle - headAngle)
        )
        val rightArm = Offset(
            end.x - headLength * cos(angle + headAngle),
            end.y - headLength * sin(angle + headAngle)
        )

        points.addAll(sampleLine(end, leftArm, 5))
        points.addAll(sampleLine(end, rightArm, 5))
        return points
    }

    fun generateGeometricShape(
        type: GeometricShapeType,
        start: Offset,
        end: Offset,
        brush: Brush
    ): Stroke {
        val minX = minOf(start.x, end.x)
        val maxX = maxOf(start.x, end.x)
        val minY = minOf(start.y, end.y)
        val maxY = maxOf(start.y, end.y)
        val width = maxOf(20f, maxX - minX)
        val height = maxOf(20f, maxY - minY)

        val points = when (type) {
            GeometricShapeType.LINE -> sampleLine(start, end)
            GeometricShapeType.RECTANGLE -> sampleRectangle(minX, minY, maxX, maxY)
            GeometricShapeType.CIRCLE -> {
                val cx = (minX + maxX) / 2f
                val cy = (minY + maxY) / 2f
                sampleCircle(cx, cy, width / 2f, height / 2f)
            }
            GeometricShapeType.TRIANGLE -> {
                val pTop = Offset((minX + maxX) / 2f, minY)
                val pBottomRight = Offset(maxX, maxY)
                val pBottomLeft = Offset(minX, maxY)
                sampleTriangle(pTop, pBottomRight, pBottomLeft)
            }
            GeometricShapeType.ARROW -> sampleArrow(start, end)
        }
        return createStrokeFromPoints(points, brush)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SMART CONNECTORS & BOX ANCHOR POINTS
    // ─────────────────────────────────────────────────────────────────────────

    fun extractCanvasAnchors(
        strokes: List<Stroke>,
        textBoxes: List<TextBoxElement>,
        imageElements: List<ImageElement>
    ): List<ShapeAnchorPoint> {
        val anchors = ArrayList<ShapeAnchorPoint>(
            (textBoxes.size + imageElements.size) * 4 + 16
        )

        fun addBoxAnchors(
            minX: Float,
            minY: Float,
            maxX: Float,
            maxY: Float,
            targetStroke: Stroke? = null,
            targetTextBoxId: String? = null,
            targetImageId: String? = null
        ) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            anchors.add(ShapeAnchorPoint(Offset(cx, minY), Offset(0f, -1f), targetStroke, targetTextBoxId, targetImageId, 0))
            anchors.add(ShapeAnchorPoint(Offset(maxX, cy), Offset(1f, 0f), targetStroke, targetTextBoxId, targetImageId, 1))
            anchors.add(ShapeAnchorPoint(Offset(cx, maxY), Offset(0f, 1f), targetStroke, targetTextBoxId, targetImageId, 2))
            anchors.add(ShapeAnchorPoint(Offset(minX, cy), Offset(-1f, 0f), targetStroke, targetTextBoxId, targetImageId, 3))
        }

        for (tb in textBoxes) {
            addBoxAnchors(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height, targetTextBoxId = tb.id)
        }
        for (img in imageElements) {
            addBoxAnchors(img.x, img.y, img.x + img.width, img.y + img.height, targetImageId = img.id)
        }

        val tmp = StrokeInput()
        for (stroke in strokes) {
            val cnt = stroke.inputs.size
            if (cnt < 4) continue
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            stroke.inputs.populate(0, tmp)
            val firstX = tmp.x
            val firstY = tmp.y
            for (i in 0 until cnt) {
                stroke.inputs.populate(i, tmp)
                if (tmp.x < minX) minX = tmp.x
                if (tmp.x > maxX) maxX = tmp.x
                if (tmp.y < minY) minY = tmp.y
                if (tmp.y > maxY) maxY = tmp.y
            }
            val lastX = tmp.x
            val lastY = tmp.y
            val w = maxX - minX
            val h = maxY - minY
            if (w >= 65f && h >= 45f) {
                val closeDist = hypot(lastX - firstX, lastY - firstY)
                if (closeDist <= max(45f, min(w, h) * 0.35f)) {
                    addBoxAnchors(minX, minY, maxX, maxY, targetStroke = stroke)
                }
            }
        }
        return anchors
    }

    fun resolveAnchorPoint(
        anchor: ShapeAnchorPoint,
        textBoxes: List<TextBoxElement>,
        imageElements: List<ImageElement>
    ): ShapeAnchorPoint? {
        fun anchorFromBounds(minX: Float, minY: Float, maxX: Float, maxY: Float): ShapeAnchorPoint {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val (pos, norm) = when (anchor.anchorIndex) {
                0 -> Offset(cx, minY) to Offset(0f, -1f)
                1 -> Offset(maxX, cy) to Offset(1f, 0f)
                2 -> Offset(cx, maxY) to Offset(0f, 1f)
                else -> Offset(minX, cy) to Offset(-1f, 0f)
            }
            return anchor.copy(position = pos, normal = norm)
        }

        anchor.targetTextBoxId?.let { tbId ->
            val tb = textBoxes.firstOrNull { it.id == tbId } ?: return null
            return anchorFromBounds(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height)
        }
        anchor.targetImageId?.let { imgId ->
            val img = imageElements.firstOrNull { it.id == imgId } ?: return null
            return anchorFromBounds(img.x, img.y, img.x + img.width, img.y + img.height)
        }
        val st = anchor.targetStroke ?: return null
        val cnt = st.inputs.size
        if (cnt <= 0) return null
        val tmp = StrokeInput()
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in 0 until cnt) {
            st.inputs.populate(i, tmp)
            if (tmp.x < minX) minX = tmp.x
            if (tmp.x > maxX) maxX = tmp.x
            if (tmp.y < minY) minY = tmp.y
            if (tmp.y > maxY) maxY = tmp.y
        }
        return anchorFromBounds(minX, minY, maxX, maxY)
    }

    fun getStrokeBounds(stroke: Stroke): Rect? {
        val cnt = stroke.inputs.size
        if (cnt <= 0) return null
        val tmp = StrokeInput()
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in 0 until cnt) {
            stroke.inputs.populate(i, tmp)
            if (tmp.x < minX) minX = tmp.x
            if (tmp.x > maxX) maxX = tmp.x
            if (tmp.y < minY) minY = tmp.y
            if (tmp.y > maxY) maxY = tmp.y
        }
        return Rect(minX, minY, maxX, maxY)
    }

    private fun pointToSegmentDist(p: Offset, a: Offset, b: Offset): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lenSq = abx * abx + aby * aby
        if (lenSq < 0.0001f) return (p - a).getDistance()
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
        val proj = Offset(a.x + abx * t, a.y + aby * t)
        return (p - proj).getDistance()
    }

    fun findConnectorAt(
        worldPt: Offset,
        bindings: List<com.lernspace.app.ui.workspace.model.ConnectorBinding>,
        hitRadius: Float
    ): com.lernspace.app.ui.workspace.model.ConnectorBinding? {
        val tmp = StrokeInput()
        var best: com.lernspace.app.ui.workspace.model.ConnectorBinding? = null
        var bestDist = hitRadius
        for (i in bindings.indices.reversed()) {
            val b = bindings[i]
            val pts = b.connectorStroke.inputs
            if (pts.size < 2) continue
            pts.populate(0, tmp)
            var prev = Offset(tmp.x, tmp.y)
            for (k in 1 until pts.size) {
                pts.populate(k, tmp)
                val cur = Offset(tmp.x, tmp.y)
                val d = pointToSegmentDist(worldPt, prev, cur)
                if (d <= bestDist) {
                    bestDist = d
                    best = b
                }
                prev = cur
            }
        }
        return best
    }

    fun findClosedShapeStrokeAt(
        worldPt: Offset,
        strokes: List<Stroke>,
        bindings: List<com.lernspace.app.ui.workspace.model.ConnectorBinding>,
        hitPad: Float
    ): Pair<Stroke, Rect>? {
        val connSet = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
        bindings.forEach { connSet.add(it.connectorStroke) }
        val tmp = StrokeInput()
        for (i in strokes.indices.reversed()) {
            val st = strokes[i]
            if (st in connSet) continue
            val cnt = st.inputs.size
            if (cnt < 4) continue
            val bounds = getStrokeBounds(st) ?: continue
            if (bounds.width < 65f || bounds.height < 45f) continue
            st.inputs.populate(0, tmp)
            val fx = tmp.x
            val fy = tmp.y
            st.inputs.populate(cnt - 1, tmp)
            val closeDist = hypot(tmp.x - fx, tmp.y - fy)
            if (closeDist > max(45f, min(bounds.width, bounds.height) * 0.35f)) continue
            if (worldPt.x in (bounds.left - hitPad)..(bounds.right + hitPad) &&
                worldPt.y in (bounds.top - hitPad)..(bounds.bottom + hitPad)
            ) {
                return st to bounds
            }
        }
        return null
    }

    fun findNearestAnchor(
        worldPt: Offset,
        anchors: List<ShapeAnchorPoint>,
        snapRadius: Float
    ): ShapeAnchorPoint? {
        var best: ShapeAnchorPoint? = null
        var bestDist = snapRadius
        for (a in anchors) {
            val d = (a.position - worldPt).getDistance()
            if (d <= bestDist) {
                bestDist = d
                best = a
            }
        }
        return best
    }

    fun buildConnectorPathPoints(
        start: Offset,
        end: Offset,
        lineType: ConnectorLineType,
        startNormal: Offset? = null,
        endNormal: Offset? = null
    ): List<Offset> {
        val dist = (end - start).getDistance()
        if (dist < 2f) return listOf(start, end)

        return when (lineType) {
            ConnectorLineType.STRAIGHT -> sampleLine(start, end)
            ConnectorLineType.ELBOW -> {
                val dx = end.x - start.x
                val dy = end.y - start.y
                val horizontalFirst = when {
                    startNormal != null && abs(startNormal.x) > abs(startNormal.y) -> true
                    startNormal != null && abs(startNormal.y) > abs(startNormal.x) -> false
                    else -> abs(dx) >= abs(dy)
                }
                val pts = mutableListOf<Offset>()
                if (horizontalFirst) {
                    val midX = (start.x + end.x) * 0.5f
                    val p1 = Offset(midX, start.y)
                    val p2 = Offset(midX, end.y)
                    pts.addAll(sampleLine(start, p1))
                    pts.addAll(sampleLine(p1, p2).drop(1))
                    pts.addAll(sampleLine(p2, end).drop(1))
                } else {
                    val midY = (start.y + end.y) * 0.5f
                    val p1 = Offset(start.x, midY)
                    val p2 = Offset(end.x, midY)
                    pts.addAll(sampleLine(start, p1))
                    pts.addAll(sampleLine(p1, p2).drop(1))
                    pts.addAll(sampleLine(p2, end).drop(1))
                }
                pts
            }
            ConnectorLineType.CURVED -> {
                val handleLen = (dist * 0.42f).coerceIn(36f, 220f)
                val dx = end.x - start.x
                val dy = end.y - start.y
                val autoStartNormal = if (abs(dx) >= abs(dy)) {
                    Offset(if (dx >= 0f) 1f else -1f, 0f)
                } else {
                    Offset(0f, if (dy >= 0f) 1f else -1f)
                }
                val autoEndNormal = if (abs(dx) >= abs(dy)) {
                    Offset(if (dx >= 0f) -1f else 1f, 0f)
                } else {
                    Offset(0f, if (dy >= 0f) -1f else 1f)
                }
                val n1 = startNormal ?: autoStartNormal
                val n2 = endNormal ?: autoEndNormal
                val c1 = start + n1 * handleLen
                val c2 = end + n2 * handleLen
                val steps = max(24, (dist / 8f).toInt().coerceAtMost(96))
                val pts = ArrayList<Offset>(steps + 1)
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val u = 1f - t
                    val uu = u * u
                    val tt = t * t
                    val p = Offset(
                        x = uu * u * start.x + 3f * uu * t * c1.x + 3f * u * tt * c2.x + tt * t * end.x,
                        y = uu * u * start.y + 3f * uu * t * c1.y + 3f * u * tt * c2.y + tt * t * end.y
                    )
                    pts.add(p)
                }
                pts
            }
        }
    }

    private fun appendEndpointPoints(
        out: MutableList<Offset>,
        tip: Offset,
        tangentOut: Offset,
        endpoint: ConnectorEndpoint,
        arrowLen: Float,
        dotRadius: Float
    ) {
        when (endpoint) {
            ConnectorEndpoint.NONE -> Unit
            ConnectorEndpoint.ARROW -> {
                val angle = atan2(tangentOut.y, tangentOut.x)
                val headAngle = Math.toRadians(32.0).toFloat()
                val leftWing = Offset(
                    tip.x - arrowLen * cos(angle - headAngle),
                    tip.y - arrowLen * sin(angle - headAngle)
                )
                val rightWing = Offset(
                    tip.x - arrowLen * cos(angle + headAngle),
                    tip.y - arrowLen * sin(angle + headAngle)
                )
                out.addAll(sampleLine(tip, leftWing).drop(1))
                out.addAll(sampleLine(leftWing, tip).drop(1))
                out.addAll(sampleLine(tip, rightWing).drop(1))
                out.addAll(sampleLine(rightWing, tip).drop(1))
            }
            ConnectorEndpoint.DOT -> {
                val circlePts = sampleCircle(tip.x, tip.y, dotRadius, dotRadius)
                out.addAll(circlePts)
                out.add(tip)
            }
        }
    }

    fun generateConnectorStroke(
        start: Offset,
        end: Offset,
        lineType: ConnectorLineType,
        startEndpoint: ConnectorEndpoint,
        endEndpoint: ConnectorEndpoint,
        startNormal: Offset? = null,
        endNormal: Offset? = null,
        brush: Brush
    ): Stroke {
        val body = buildConnectorPathPoints(start, end, lineType, startNormal, endNormal)
        val dist = (end - start).getDistance()
        val arrowLen = min(32f, max(16f, dist * 0.2f))
        val dotRadius = max(5f, brush.size * 1.1f)

        val points = mutableListOf<Offset>()
        if (startEndpoint != ConnectorEndpoint.NONE && body.size >= 2) {
            val startTangent = (body.first() - body[1])
            points.add(start)
            appendEndpointPoints(points, start, startTangent, startEndpoint, arrowLen, dotRadius)
        }
        points.addAll(body)
        if (endEndpoint != ConnectorEndpoint.NONE && body.size >= 2) {
            val endTangent = (body.last() - body[body.size - 2])
            appendEndpointPoints(points, end, endTangent, endEndpoint, arrowLen, dotRadius)
        }
        return createStrokeFromPoints(points, brush)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // ACCURATE SHAPE RECOGNITION (HOLD-TO-REFINE)
    // ─────────────────────────────────────────────────────────────────────────

    fun refineStroke(stroke: Stroke): Stroke? {
        val rawPoints = extractPoints(stroke)
        if (rawPoints.size < 6) return null

        val start = rawPoints.first()
        val end = rawPoints.last()

        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        var totalPathLength = 0f
        for (i in 0 until rawPoints.size) {
            val p = rawPoints[i]
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
            if (i > 0) {
                totalPathLength += (p - rawPoints[i - 1]).getDistance()
            }
        }

        val width = maxX - minX
        val height = maxY - minY
        val diagonal = hypot(width, height)
        if (diagonal < 35f || totalPathLength < 40f) return null

        val startEndDist = (end - start).getDistance()

        // ── 1. STRAIGHT LINE RECOGNITION ──
        // If start-to-end distance is a large portion of the total path length, it's open & straight!
        val straightness = startEndDist / totalPathLength
        if (straightness > 0.80f && startEndDist > 45f && (startEndDist / diagonal > 0.60f)) {
            var snappedEnd = end
            // Snap to horizontal if angle is within ~8 degrees
            if (abs(end.y - start.y) < 0.12f * startEndDist) {
                snappedEnd = Offset(end.x, start.y)
            }
            // Snap to vertical if angle is within ~8 degrees
            else if (abs(end.x - start.x) < 0.12f * startEndDist) {
                snappedEnd = Offset(start.x, end.y)
            }
            // Snap to 45 degree diagonal
            else if (abs(abs(end.x - start.x) - abs(end.y - start.y)) < 0.14f * startEndDist) {
                val signX = if (end.x >= start.x) 1f else -1f
                val signY = if (end.y >= start.y) 1f else -1f
                val avgLen = (abs(end.x - start.x) + abs(end.y - start.y)) / 2f
                snappedEnd = Offset(start.x + signX * avgLen, start.y + signY * avgLen)
            }
            return createStrokeFromPoints(sampleLine(start, snappedEnd), stroke.brush)
        }

        // ── 2. CLOSED GEOMETRIC SHAPES (Triangle, Rectangle, Circle/Oval) ──
        val isClosed = (startEndDist / diagonal < 0.50f) || (startEndDist < 80f)
        if (isClosed) {
            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            val boxArea = maxOf(1f, width * height)
            val polyArea = computePolygonArea(rawPoints)
            val areaRatio = polyArea / boxArea // Triangle: <= 0.60 | Circle: ~0.785 | Box: >= 0.78

            // Simplify using Douglas-Peucker to identify distinct corner vertices
            val simplified = douglasPeucker(rawPoints, epsilon = diagonal * 0.08f)
            val cornerCount = maxOf(3, simplified.size - 1)

            // ── 1. NORMALIZED RADIAL METRICS ──
            // For any ellipse/circle: dxNorm^2 + dyNorm^2 = 1.0 everywhere on the perimeter.
            // Ideal circle/oval: maxNormDist = 1.0, minNormDist = 1.0, spread = 0.0.
            // Hand-drawn circle/oval: maxNormDist is always in [1.02, 1.18], spread < 0.22.
            // Ideal rectangle/square: corner points have distance sqrt(1^2 + 1^2) = 1.414!
            // Hand-drawn rectangle/square: maxNormDist is always in [1.30, 1.48], spread > 0.28!
            val rx = maxOf(1f, width / 2f)
            val ry = maxOf(1f, height / 2f)
            var maxNormDist = 0f
            var minNormDist = Float.MAX_VALUE
            var sumNormalizedDistDiff = 0f

            for (p in rawPoints) {
                val dxNorm = (p.x - cx) / rx
                val dyNorm = (p.y - cy) / ry
                val distNorm = sqrt(dxNorm * dxNorm + dyNorm * dyNorm)
                if (distNorm > maxNormDist) maxNormDist = distNorm
                if (distNorm < minNormDist) minNormDist = distNorm
                sumNormalizedDistDiff += abs(distNorm - 1f)
            }
            val avgCircleDeviation = sumNormalizedDistDiff / rawPoints.size
            val radialSpread = maxNormDist - minNormDist

            // ── 2. CORNER SHARPNESS ANALYSIS (Douglas-Peucker) ──
            // In a rectangle, adjacent edges form sharp turns near 90 degrees (60° - 120°).
            // In a circle/oval, all vertices have very obtuse angles (> 135°), so sharpTurns == 0.
            val dpePts = if (simplified.size >= 4) simplified else rawPoints
            var sharpCornerCount = 0
            for (i in dpePts.indices) {
                val prev = dpePts[(i - 1 + dpePts.size) % dpePts.size]
                val curr = dpePts[i]
                val next = dpePts[(i + 1) % dpePts.size]
                val v1 = prev - curr
                val v2 = next - curr
                val len1 = v1.getDistance()
                val len2 = v2.getDistance()
                if (len1 > 12f && len2 > 12f) {
                    val dot = (v1.x * v2.x + v1.y * v2.y) / (len1 * len2)
                    val angleDeg = Math.toDegrees(kotlin.math.acos(dot.coerceIn(-1f, 1f)).toDouble()).toFloat()
                    if (angleDeg in 60f..120f) {
                        sharpCornerCount++
                    }
                }
            }

            // ── CHECK A: TRIANGLE ──
            // Area of a triangle can NEVER exceed 0.50-0.62 of its bounding box.
            // Mathematically, areaRatio <= 0.65 is guaranteed to be a Triangle!
            if (areaRatio <= 0.65f) {
                // Find 3 vertices that maximize the inscribed triangle area
                val candidates = if (simplified.size >= 3) {
                    simplified
                } else {
                    rawPoints.filterIndexed { idx, _ -> idx % maxOf(1, rawPoints.size / 16) == 0 }
                }

                var bestArea = -1f
                var bestCorners: List<Offset>? = null

                for (i in 0 until candidates.size) {
                    for (j in i + 1 until candidates.size) {
                        for (k in j + 1 until candidates.size) {
                            val pA = candidates[i]
                            val pB = candidates[j]
                            val pC = candidates[k]
                            val triArea = abs((pB.x - pA.x) * (pC.y - pA.y) - (pC.x - pA.x) * (pB.y - pA.y)) / 2f
                            if (triArea > bestArea) {
                                bestArea = triArea
                                bestCorners = listOf(pA, pB, pC)
                            }
                        }
                    }
                }

                val pts = (bestCorners ?: listOf(
                    Offset(cx, minY),
                    Offset(maxX, maxY),
                    Offset(minX, maxY)
                )).toMutableList()

                // Straighten nearly horizontal base or vertical edges
                for (i in 0..2) {
                    val j = (i + 1) % 3
                    if (abs(pts[i].y - pts[j].y) < maxOf(8f, height * 0.08f)) {
                        val avgY = (pts[i].y + pts[j].y) / 2f
                        pts[i] = Offset(pts[i].x, avgY)
                        pts[j] = Offset(pts[j].x, avgY)
                    }
                    if (abs(pts[i].x - pts[j].x) < maxOf(8f, width * 0.08f)) {
                        val avgX = (pts[i].x + pts[j].x) / 2f
                        pts[i] = Offset(avgX, pts[i].y)
                        pts[j] = Offset(avgX, pts[j].y)
                    }
                }

                return createStrokeFromPoints(sampleTriangle(pts[0], pts[1], pts[2]), stroke.brush)
            }

            // ── CHECK B: RECTANGLE / SQUARE vs CIRCLE / OVAL ──
            // If corner distance reaches >= 1.25 and spread >= 0.24, or has >= 3 sharp 90-deg corners -> RECTANGLE!
            // Otherwise, it is a smooth CIRCLE / OVAL!
            val isRectangle = (maxNormDist >= 1.25f && radialSpread >= 0.24f) || (sharpCornerCount >= 3 && areaRatio >= 0.68f)

            if (isRectangle) {
                val isSquare = abs(width - height) / maxOf(width, height) < 0.18f
                val finalW = if (isSquare) maxOf(width, height) else width
                val finalH = if (isSquare) maxOf(width, height) else height
                val fMinX = if (isSquare) cx - finalW / 2f else minX
                val fMaxX = if (isSquare) cx + finalW / 2f else maxX
                val fMinY = if (isSquare) cy - finalH / 2f else minY
                val fMaxY = if (isSquare) cy + finalH / 2f else maxY
                return createStrokeFromPoints(sampleRectangle(fMinX, fMinY, fMaxX, fMaxY), stroke.brush)
            } else {
                // Circle / Oval
                val isNearSquare = abs(width - height) / maxOf(width, height) < 0.22f
                val finalRx = if (isNearSquare) (rx + ry) / 2f else rx
                val finalRy = if (isNearSquare) (rx + ry) / 2f else ry
                return createStrokeFromPoints(sampleCircle(cx, cy, finalRx, finalRy), stroke.brush)
            }
        }

        return null
    }
}
