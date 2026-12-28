package cz.parma.fit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.hypot

/** Local movement diagrams, independent of the external technique videos. */
internal class MoveGuide(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val bandDash = android.graphics.DashPathEffect(floatArrayOf(5f,4f),0f)
    private var currentId: String? = null
    private var strokes = emptyList<Stroke>()

    init {
        visibility = GONE
    }

    fun showMove(id: String?) {
        if (id == currentId) return
        currentId = id
        strokes = id?.let(::exercisePose).orEmpty().sortedBy { it.ink.ordinal }
        visibility = if (strokes.isEmpty()) GONE else VISIBLE
        contentDescription = moves.firstOrNull { it.id == id }?.let {
            "Ukázka pohybu • ${it.name} • ${it.position}. ${it.how}"+it.optionalBand?.let { tip -> " $tip" }.orEmpty()
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (strokes.isEmpty()) return
        val scale = minOf(width / 120f, height / 116f)
        if (scale <= 0f) return
        val checkpoint = canvas.save()
        canvas.translate((width - 120f * scale) / 2f, (height - 116f * scale) / 2f)
        canvas.scale(scale, scale)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(13, 26, 40)
        canvas.drawRoundRect(0f, 0f, 120f, 116f, 14f, 14f, paint)
        for ((ink, p, band) in strokes) {
            paint.style = Paint.Style.STROKE
            paint.pathEffect = if (band) bandDash else null
            paint.color = if (band) Color.rgb(125,240,153) else when (ink) {
                Ink.SUPPORT -> Color.rgb(107, 136, 158)
                Ink.BODY, Ink.HEAD -> Color.rgb(225, 238, 250)
                Ink.ACTIVE -> Color.rgb(99, 221, 240)
                Ink.ARROW -> Color.rgb(255, 205, 116)
            }
            paint.strokeWidth = when (ink) {
                Ink.SUPPORT -> 3f
                Ink.ARROW -> 2.8f
                Ink.ACTIVE -> 7f
                else -> 5f
            }
            if (ink == Ink.HEAD) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(p[0].toFloat(), p[1].toFloat(), 8f, paint)
                continue
            }
            path.rewind()
            path.moveTo(p[0].toFloat(), p[1].toFloat())
            for (i in 2 until p.size step 2) path.lineTo(p[i].toFloat(), p[i+1].toFloat())
            canvas.drawPath(path, paint)
            if (ink == Ink.ARROW) {
                val n = p.size
                val x = p[n-2].toFloat()
                val y = p[n-1].toFloat()
                val dx = x - p[n-4]
                val dy = y - p[n-3]
                val length = hypot(dx, dy)
                if (length == 0f) continue
                val u = dx / length
                val v = dy / length
                canvas.drawLine(x, y, x - 5*u + 3*v, y - 5*v - 3*u, paint)
                canvas.drawLine(x, y, x - 5*u - 3*v, y - 5*v + 3*u, paint)
            }
        }
        paint.pathEffect = null
        canvas.restoreToCount(checkpoint)
    }
}
