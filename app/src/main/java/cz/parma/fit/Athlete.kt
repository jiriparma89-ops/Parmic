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

internal enum class RegionStage { NONE, PLANNED, RECORDED, BOTH }

internal fun regionStage(area:ZoneBody,planned:Set<ZoneBody>,recorded:Set<ZoneBody>) = when {
    area in planned && area in recorded -> RegionStage.BOTH
    area in recorded -> RegionStage.RECORDED
    area in planned -> RegionStage.PLANNED
    else -> RegionStage.NONE
}

internal class Athlete(context:Context,private val dark:Boolean):View(context) {
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private val halo=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader=RadialGradient(0f,75f,53f,if(dark) 0x3039deba else 0x1810a782,Color.TRANSPARENT,Shader.TileMode.CLAMP)
    }
    private val edge=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style=Paint.Style.STROKE
        strokeWidth=1.1f
        strokeJoin=Paint.Join.ROUND
        color=if(dark) 0xff42e9c2.toInt() else 0xff006957.toInt()
    }
    private fun path(code:String)=requireNotNull(PathParser.createPathFromPathData(code))
    private val face=path("M-8 12 Q-9 2 0 2 Q9 2 8 12 L7 18 Q2 25 0 24 Q-2 25 -7 18 Z")
    private val plates=listOf(
        ZoneBody.NECK to "M0 26 L5 24 Q4 30 13 32 L2 36 L0 33 Z",
        ZoneBody.SHOULDER to "M14 33 Q26 32 27 47 Q23 45 19 45 L12 37 Z",
        ZoneBody.CHEST to "M1 38 L11 35 Q16 39 19 47 Q14 53 1 51 Z",
        ZoneBody.ARM to "M20 47 Q25 46 27 49 L29 62 L25 67 Q20 61 20 47 Z M25 69 L30 64 Q34 69 34 85 L31 86 Z M31 88 L35 87 L37 94 L35 100 L32 99 L30 93 Z",
        ZoneBody.TRUNK to "M1 53 L10 53 L9 59 L1 58 Z M1 60 L9 61 L8 67 L1 66 Z M1 68 L8 69 L7 75 L1 77 Z M12 53 L18 50 L14 65 L15 72 L9 76 Z",
        ZoneBody.HIP to "M1 79 L15 74 L17 82 L8 89 L1 87 Z",
        ZoneBody.THIGH to "M1 89 L8 91 L17 85 Q22 94 15 119 L9 121 Q4 116 1 89 Z M9 123 L15 121 L15 127 L10 128 Z",
        ZoneBody.CALF to "M10 130 L15 129 Q21 136 16 151 L14 166 L10 166 Q7 137 10 130 Z M10 168 L15 168 L21 175 L20 177 L9 177 Z"
    ).map { (area,shape)->area to path(shape) }
    var planned:Set<ZoneBody> = emptySet()
        set(value){ field=value; invalidate() }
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
        canvas.drawOval(-37f,15f,37f,150f,halo)
        pen.color=muted
        canvas.drawPath(face,pen)
        repeat(2) { side ->
            canvas.scale(-1f,1f)
            for((area,shape) in plates){
                val stage=regionStage(area,planned,active)
                pen.color=when(stage) {
                    RegionStage.BOTH,RegionStage.RECORDED -> if(dark) 0xffffb44c.toInt() else 0xffbe4408.toInt()
                    RegionStage.PLANNED -> bright
                    RegionStage.NONE -> muted
                }
                pen.alpha=if(side==1 || stage!=RegionStage.NONE) 255 else 204
                canvas.drawPath(shape,pen)
                if(stage==RegionStage.BOTH) canvas.drawPath(shape,edge)
            }
        }
        canvas.restoreToCount(save)
    }
}
