package cz.parma.fit

import android.content.Context
import android.graphics.*
import android.view.View
import androidx.core.graphics.PathParser

// Original local schematic. A highlighted region denotes a muscle group,
// not measured activation or a reconstruction of the user's body.
internal enum class ZoneBody { NECK, SHOULDER, CHEST, ARM, TRUNK, HIP, THIGH, CALF }
internal fun muscleMap(id:String):Set<ZoneBody> {
    val m=moves.firstOrNull { it.id==id }?.muscle ?: return emptySet()
    return buildSet {
        fun has(vararg hints:String)=hints.any { it in m }
        if(has("šíje","krku","trapéz")) add(ZoneBody.NECK)
        if(has("ramen","trapéz","lopat","horní záda")) add(ZoneBody.SHOULDER)
        if(has("prsa","hrudní","záda","lopat")) add(ZoneBody.CHEST)
        if(has("paže","cepsy","předloktí")) add(ZoneBody.ARM)
        if(has("trup","bři","bedra","střed","boky","zádový")) add(ZoneBody.TRUNK)
        if(has("kyčle","hýždě","boky")) add(ZoneBody.HIP)
        if(has("stehn")) add(ZoneBody.THIGH)
        if(has("lýtka","holeně","kotníky")) add(ZoneBody.CALF)
    }
}

internal class Athlete(context:Context,private val dark:Boolean):View(context) {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private fun path(code:String)=requireNotNull(PathParser.createPathFromPathData(code))
    private val face=path("M-8 12 Q-8 2 0 2 Q8 2 8 12 L7 18 Q4 24 0 24 Q-4 24 -7 18 Z")
    private val plates=listOf(
        ZoneBody.NECK to "M0 26 L5 24 L6 30 L14 34 L0 38 Z",
        ZoneBody.SHOULDER to "M15 34 Q26 33 27 48 L19 46 L13 40 Z",
        ZoneBody.CHEST to "M1 40 L12 38 L19 48 L15 56 L1 54 Z",
        ZoneBody.ARM to "M20 48 L27 51 L29 66 L25 68 L20 60 Z M25 70 L30 68 L33 78 L34 90 L30 91 L25 80 Z M30 93 L35 92 L36 100 L32 103 L29 99 Z",
        ZoneBody.TRUNK to "M1 56 L10 57 L9 65 L1 64 Z M1 66 L9 67 L8 76 L1 78 Z M12 57 L17 57 L14 72 L10 76 Z",
        ZoneBody.HIP to "M1 80 L14 75 L17 86 L10 94 L1 90 Z",
        ZoneBody.THIGH to "M1 92 L10 97 L17 89 L18 104 L14 125 L8 126 L4 110 Z",
        ZoneBody.CALF to "M8 128 L14 127 Q20 137 15 150 L13 165 L9 165 L7 144 Z M9 167 L14 167 L20 175 L19 177 L7 177 Z"
    ).map { (area,shape)->area to path(shape) }
    var active:Set<ZoneBody> = emptySet()
        set(value){ field=value; invalidate() }

    override fun onDraw(canvas:Canvas) {
        val scale=minOf(width/80f,height/184f)
        if(scale<=0f)return
        val save=canvas.save()
        canvas.translate(width/2f,(height-180*scale)/2)
        canvas.scale(scale,scale)
        val bright=if(dark) 0xff42e9c2.toInt() else 0xff00755f.toInt()
        val muted=if(dark) 0xff7897b1.toInt() else 0xff8395ab.toInt()
        pen.color=muted
        canvas.drawPath(face,pen)
        repeat(2) { side ->
            canvas.scale(-1f,1f)
            for((area,shape) in plates){
                pen.color=when {
                    area in active -> if(dark) 0xffffb44c.toInt() else 0xffbe4408.toInt()
                    active.isEmpty() && area in setOf(ZoneBody.SHOULDER,ZoneBody.CHEST,ZoneBody.TRUNK) -> bright
                    else -> muted
                }
                pen.alpha=if(side==1 || area in active) 255 else 204
                canvas.drawPath(shape,pen)
            }
        }
        canvas.restoreToCount(save)
    }
}
