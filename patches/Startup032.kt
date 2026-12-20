package com.ddownloader.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable internal fun StartupScreen032() {
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF07152E))) {
        val compact=maxHeight<480.dp
        val mark=if(compact)68.dp else 98.dp
        val halo=if(compact)104.dp else 158.dp
        Canvas(Modifier.fillMaxSize()) {
            val w=size.width
            val h=size.height
            val cyan=Color(0xFF65EBFF)
            drawRect(Brush.linearGradient(listOf(Color(0xFF0D3280),Color(0xFF081A3A),Color(0xFF06132D),Color(0xFF005F76)),
                start=Offset(0f,0f),end=Offset(w*.86f,h)))
            drawRect(Brush.radialGradient(listOf(Color(0x442358F2),Color.Transparent),Offset(w*.04f,h*.11f),w*.92f))
            drawRect(Brush.radialGradient(listOf(Color(0x4400D8C4),Color.Transparent),Offset(w*.88f,h*.99f),w*.68f))
            // Latitude lines and routes over a cropped globe, kept outside the wordmark.
            val radius=minOf(w*.93f,h*.74f)
            val center=Offset(w*.49f,h*.79f+radius)
            val stroke=Stroke(width=.8.dp.toPx())
            rotate(-13f,center) {
                drawCircle(cyan.copy(alpha=.30f),radius,center,style=stroke)
                for(i in 1..5){
                    val rx=radius*i/6f
                    drawOval(cyan.copy(alpha=.14f),Offset(center.x-rx,center.y-radius),Size(rx*2,radius*2),style=stroke)
                }
                for(i in 1..5){
                    val ry=radius*(1f-i*.061f)
                    drawOval(cyan.copy(alpha=.12f),Offset(center.x-radius,center.y-ry),Size(2*radius,2*ry),style=stroke)
                }
            }
            fun point(angle:Double)=Offset(center.x+radius*sin(angle).toFloat(),center.y-radius*cos(angle).toFloat())
            fun route(start:Double,end:Double,lift:Float){
                val a=point(start)
                val b=point(end)
                val path=Path().apply{
                    moveTo(a.x,a.y)
                    quadraticBezierTo((a.x+b.x)*.5f,minOf(a.y,b.y)-lift*h,b.x,b.y)
                }
                drawPath(path,Brush.horizontalGradient(listOf(Color(0xFF457DFF),cyan),a.x,b.x),alpha=.54f,style=stroke)
                for(p in listOf(a,b)){
                    drawCircle(cyan.copy(alpha=.13f),7.dp.toPx(),p)
                    drawCircle(cyan,2.2.dp.toPx(),p)
                }
            }
            if(!compact){
                route(-.48,.21,.17f)
                route(-.25,.48,.115f)
                route(-.48,-.25,.07f)
            }
        }
        Column(Modifier.align(Alignment.Center).offset(y=if(compact)0.dp else (-20).dp)
            .fillMaxWidth().padding(horizontal=16.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Box(Modifier.size(halo),contentAlignment=Alignment.Center){
                Canvas(Modifier.fillMaxSize()){
                    val r=size.minDimension*.487f
                    drawCircle(Brush.radialGradient(listOf(Color(0x772E99FF),Color.Transparent)),r)
                    drawCircle(Color(0x426EBCFF),r,style=Stroke(.8.dp.toPx()))
                    drawCircle(Color(0x2276CBFF),r*.89f,style=Stroke(.8.dp.toPx()))
                    for(a in listOf(-.77,2.37)){
                        val node=Offset(center.x+r*cos(a).toFloat(),center.y+r*sin(a).toFloat())
                        drawCircle(Color(0x3054ECFF),6.dp.toPx(),node)
                        drawCircle(Color(0xFF86EDFF),2.3.dp.toPx(),node)
                    }
                }
                Image(painterResource(R.drawable.dd_brand_original),contentDescription=null,
                    modifier=Modifier.size(mark),contentScale=ContentScale.Fit)
            }
            Spacer(Modifier.height(if(compact)8.dp else 17.dp))
            Text("DDownloader",fontWeight=FontWeight.Bold,fontSize=if(compact)26.sp else 33.sp,
                letterSpacing=(-.8).sp,color=Color.White,textAlign=TextAlign.Center)
            Spacer(Modifier.height(5.dp))
            Text("by Muhammad Daud",fontSize=14.sp,letterSpacing=.35.sp,color=Color(0xFFBBD9F1))
        }
        if(!compact)Text("www.ddownloader.tech",Modifier.align(Alignment.BottomCenter)
            .navigationBarsPadding().padding(bottom=22.dp),color=Color(0xFFE1F7FF),fontSize=13.sp,letterSpacing=.4.sp)
    }
}
