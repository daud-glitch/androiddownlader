package com.ddownloader.app

import android.app.Activity
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup

/**
 * A disposable native drawing layer. It never replaces the activity's Compose content
 * or creates a new activity, and does not own application state.
 */
internal class NativeBrandSplash102(context: Context, private val finished: () -> Unit) : View(context) {
    private val logo = BitmapFactory.decodeResource(resources, R.drawable.dd_brand_original)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val blue = Color.rgb(21,101,216)
    private val ink = Color.rgb(16,44,84)
    private var scheduled = false
    private val removeTask = Runnable {
        (parent as? ViewGroup)?.removeView(this)
        finished()
    }
    init {
        isClickable = true
        contentDescription = "DDownloader is starting"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    override fun onDetachedFromWindow() {
        removeCallbacks(removeTask)
        super.onDetachedFromWindow()
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!scheduled) {
            scheduled = true
            postDelayed(removeTask, 1050L)
        }
        val w=width.toFloat()
        val h=height.toFloat()
        if(w<=0f || h<=0f) return
        p.style=Paint.Style.FILL
        p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(0xfff4f9ff.toInt(),0xffe8f3ff.toInt(),0xffd4e9ff.toInt()),null,Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w,h,p)
        p.shader=null
        val regions=arrayOf(floatArrayOf(.23f,.32f,.2f,.11f),floatArrayOf(.35f,.44f,.084f,.13f),floatArrayOf(.55f,.30f,.12f,.064f),floatArrayOf(.56f,.43f,.105f,.125f),floatArrayOf(.73f,.32f,.21f,.105f),floatArrayOf(.83f,.48f,.078f,.05f))
        p.color=0x235594d9
        for(x in 0..60) for(y in 0..39) {
            val u=x/60f; val v=.17f+y/39f*.43f
            if(regions.any { val dx=(u-it[0])/it[2]; val dy=(v-it[1])/it[3]; dx*dx+dy*dy<1f })
                canvas.drawCircle(u*w,v*h,w*.002f,p)
        }
        p.color=0x4480b6f2
        p.strokeWidth=resources.displayMetrics.density
        canvas.drawLine(0f,h*.23f,w*.27f,h*.08f,p)
        canvas.drawLine(w*.77f,h*.64f,w,h*.49f,p)
        val soft=Path().apply{
            moveTo(0f,h*.70f); cubicTo(w*.34f,h*.90f,w*.67f,h*.86f,w,h*.70f)
            lineTo(w,h*.81f); cubicTo(w*.64f,h*.95f,w*.31f,h*.94f,0f,h*.79f); close()
        }
        p.color=Color.WHITE
        p.shader=LinearGradient(0f,0f,w,h,intArrayOf(0xffb4d7ff.toInt(),0xffe5f2ff.toInt(),0xff9ccaff.toInt()),null,Shader.TileMode.CLAMP)
        canvas.drawPath(soft,p)
        val ribbon=Path().apply{
            moveTo(0f,h*.73f); cubicTo(w*.32f,h*.91f,w*.64f,h*.88f,w,h*.72f)
            lineTo(w,h*.76f); cubicTo(w*.64f,h*.925f,w*.32f,h*.95f,0f,h*.77f); close()
        }
        p.shader=LinearGradient(0f,0f,w,0f,intArrayOf(0xff6fb7ff.toInt(),0xff176bd8.toInt(),0xff439af0.toInt()),null,Shader.TileMode.CLAMP)
        canvas.drawPath(ribbon,p); p.shader=null

        val unit=minOf(w/360f,h/690f)
        val logoSize=minOf(w*.54f,h*.31f)
        val logoTop=h*.24f
        logo?.let { canvas.drawBitmap(it,null,RectF((w-logoSize)/2,logoTop,(w+logoSize)/2,logoTop+logoSize),p) }
        p.textSize=36f*unit
        p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
        p.textAlign=Paint.Align.LEFT
        val baseline=logoTop+logoSize+30f*unit
        val firstWidth=p.measureText("d")
        val left=(w-p.measureText("ddownloader"))/2
        p.color=blue;canvas.drawText("d",left,baseline,p)
        p.color=ink;canvas.drawText("downloader",left+firstWidth,baseline,p)
        p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);p.textSize=12f*unit
        canvas.drawText("FAST  •  EASY  •  EVERYTHING",w/2,baseline+24f*unit,p)
        val rowY=baseline+58f*unit
        // Four line-art file category glyphs.
        p.color=blue;p.style=Paint.Style.STROKE;p.strokeWidth=1.8f;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND
        for(i in 0..3){
            val x=w/2+(i-1.5f)*58f*unit
            canvas.save();canvas.translate(x,rowY);canvas.scale(unit,unit)
            val q=Path()
            when(i){
                0->{canvas.drawRoundRect(-13f,-9f,13f,9f,3f,3f,p);q.moveTo(-3f,-5f);q.lineTo(5f,0f);q.lineTo(-3f,5f);q.close()}
                1->{q.moveTo(-3f,8f);q.lineTo(-3f,-10f);q.lineTo(10f,-13f);q.lineTo(10f,4f);q.moveTo(-3f,-5f);q.lineTo(10f,-8f);canvas.drawOval(-10f,4f,-3f,10f,p);canvas.drawOval(3f,0f,10f,6f,p)}
                2->{canvas.drawRoundRect(-12f,-11f,12f,11f,2f,2f,p);canvas.drawCircle(-5f,-4f,2.4f,p);q.moveTo(-12f,8f);q.lineTo(-4f,0f);q.lineTo(1f,5f);q.lineTo(6f,-1f);q.lineTo(12f,5f)}
                else->{q.moveTo(-8f,-12f);q.lineTo(2f,-12f);q.lineTo(9f,-5f);q.lineTo(9f,12f);q.lineTo(-8f,12f);q.close();q.moveTo(2f,-12f);q.lineTo(2f,-5f);q.lineTo(9f,-5f);for(y in 0..6 step 3){q.moveTo(-4f,y.toFloat());q.lineTo(5f,y.toFloat())}}
            }
            canvas.drawPath(q,p);canvas.restore()
        }
        // A compact second row of social platform marks, below the original file icons.
        val socialY=rowY+37f*unit
        for(i in 0..3){
            val x=w/2+(i-1.5f)*58f*unit
            canvas.save();canvas.translate(x,socialY);canvas.scale(unit,unit)
            p.style=Paint.Style.FILL
            p.color=when(i){0->Color.rgb(22,22,22);1->Color.rgb(201,48,121);2->Color.rgb(20,20,20);else->Color.rgb(24,119,242)}
            canvas.drawRoundRect(-12f,-12f,12f,12f,6f,6f,p)
            p.color=Color.WHITE;p.style=Paint.Style.STROKE;p.strokeWidth=1.6f
            when(i){
                0->{canvas.drawLine(1f,-7f,1f,4f,p);canvas.drawOval(-6f,1f,1f,7f,p);canvas.drawLine(1f,-7f,6f,-3f,p)}
                1->{canvas.drawRoundRect(-8f,-8f,8f,8f,4f,4f,p);canvas.drawCircle(0f,0f,3.6f,p);p.style=Paint.Style.FILL;canvas.drawCircle(5f,-5f,1f,p)}
                2->{canvas.drawLine(-7f,-7f,7f,7f,p);canvas.drawLine(6f,-7f,-6f,7f,p)}
                else->{p.style=Paint.Style.FILL;p.typeface=Typeface.create("sans-serif",Typeface.BOLD);p.textAlign=Paint.Align.CENTER;p.textSize=24f;canvas.drawText("f",0f,8f,p)}
            }
            canvas.restore()
        }
        p.style=Paint.Style.FILL;p.color=ink;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);p.textSize=13f*unit
        canvas.drawText("www.ddownloader.tech",w/2,h*.925f,p)
    }
    companion object {
        fun show(activity: Activity, finished: () -> Unit) {
            try {
                val view=NativeBrandSplash102(activity,finished)
                activity.addContentView(view,ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT))
            } catch(error:RuntimeException) {
                android.util.Log.w("DDownloaderStartup","Skipping optional brand layer",error)
                finished()
            }
        }
    }
}
