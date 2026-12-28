package com.ddownloader.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val brandBlue = Color(0xFF1565D8)
private val brandInk = Color(0xFF102C54)

@Composable
internal fun BrandedStartup102() {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            Color(0xFFF4F9FF), Color(0xFFE8F3FF), Color(0xFFD4E9FF)
        )))
    ) {
        // Decorative network dots and sweeping blue ribbons, drawn responsively.
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val clusters = listOf(
                floatArrayOf(.23f,.32f,.20f,.11f),
                floatArrayOf(.35f,.44f,.084f,.13f),
                floatArrayOf(.55f,.30f,.12f,.064f),
                floatArrayOf(.56f,.43f,.105f,.125f),
                floatArrayOf(.73f,.32f,.21f,.105f),
                floatArrayOf(.83f,.48f,.078f,.05f)
            )
            for (x in 0..65) for (y in 0..42) {
                val u = x / 65f
                val v = .17f + y / 42f * .43f
                if (clusters.any {
                    val dx = (u-it[0])/it[2]
                    val dy = (v-it[1])/it[3]
                    dx*dx+dy*dy < 1f
                }) drawCircle(Color(0xFF5594D9).copy(alpha=.13f), radius=w*.0019f, center=Offset(u*w,v*h))
            }
            drawLine(Color(0xFF80B6F2).copy(alpha=.32f), Offset(0f,h*.23f), Offset(w*.27f,h*.08f), strokeWidth=1.dp.toPx())
            drawLine(Color(0xFF80B6F2).copy(alpha=.32f), Offset(w*.77f,h*.64f), Offset(w,h*.49f), strokeWidth=1.dp.toPx())
            val soft = Path().apply {
                moveTo(0f,h*.70f); cubicTo(w*.34f,h*.90f,w*.67f,h*.86f,w,h*.70f)
                lineTo(w,h*.81f); cubicTo(w*.64f,h*.95f,w*.31f,h*.94f,0f,h*.79f); close()
            }
            drawPath(soft, Brush.horizontalGradient(listOf(Color(0xFFB4D7FF),Color(0xFFE5F2FF),Color(0xFF9CCAFF))))
            val ribbon = Path().apply {
                moveTo(0f,h*.73f); cubicTo(w*.32f,h*.91f,w*.64f,h*.88f,w,h*.72f)
                lineTo(w,h*.76f); cubicTo(w*.64f,h*.925f,w*.32f,h*.95f,0f,h*.77f); close()
            }
            drawPath(ribbon, Brush.horizontalGradient(listOf(Color(0xFF6FB7FF),Color(0xFF176BD8),Color(0xFF439AF0))))
        }
        val density = LocalDensity.current
        val safeInsets = WindowInsets.safeDrawing
        val safeHeight = maxHeight - with(density) { safeInsets.getTop(this).toDp() + safeInsets.getBottom(this).toDp() }
        val short = safeHeight < 560.dp
        val wordmarkSize = if(maxWidth < 340.dp || short) 27.sp else 36.sp
        val logoSize = minOf(maxWidth * .54f, safeHeight * .30f, 236.dp).coerceAtLeast(64.dp)
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.align(Alignment.Center).offset(y=if(short) (-8).dp else (-24).dp).padding(horizontal=16.dp),
                horizontalAlignment=Alignment.CenterHorizontally
            ) {
                Image(painterResource(R.drawable.dd_brand_original), contentDescription=null, modifier=Modifier.size(logoSize))
                Spacer(Modifier.height(if(short) 1.dp else 6.dp))
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color=brandBlue)){append("d")}
                    append("downloader")
                }, fontWeight=FontWeight.ExtraBold, color=brandInk,
                    fontSize=wordmarkSize,
                    textAlign=TextAlign.Center, maxLines=1)
                Spacer(Modifier.height(if(short) 4.dp else 10.dp))
                Text("FAST  •  EASY  •  EVERYTHING", color=brandInk,
                    fontSize=if(short) 10.sp else 12.sp, letterSpacing=1.3.sp,
                    textAlign=TextAlign.Center)
                Spacer(Modifier.height(if(short) 10.dp else 22.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(if(short) 14.dp else 24.dp), verticalAlignment=Alignment.CenterVertically) {
                    listOf(Icons.Default.PlayCircle, Icons.Default.MusicNote, Icons.Default.Image, Icons.Default.Description).forEachIndexed { i, icon ->
                        if(i>0) Box(Modifier.width(1.dp).height(22.dp).background(Color(0xFF92B6DE)))
                        Icon(icon, contentDescription=null, tint=brandBlue, modifier=Modifier.size(if(short) 23.dp else 30.dp))
                    }
                }
            }
            Text("www.ddownloader.tech", Modifier.align(Alignment.BottomCenter).padding(bottom=if(short) 12.dp else 26.dp),
                color=brandInk, fontSize=13.sp, letterSpacing=1.1.sp, textAlign=TextAlign.Center)
        }
    }
}
