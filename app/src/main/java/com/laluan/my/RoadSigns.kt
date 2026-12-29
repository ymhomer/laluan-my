package com.laluan.my

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable internal fun RoadReference(code:String) {
    val number=roadShield(code)
    if(number==null){
        Text(code,style=MaterialTheme.typography.labelMedium,maxLines=1,modifier=Modifier.widthIn(max=95.dp))
        return
    }
    Box(Modifier.defaultMinSize(minWidth=40.dp,minHeight=25.dp),contentAlignment=Alignment.Center){
        Canvas(Modifier.matchParentSize()){
            val w=size.width
            val h=size.height
            val shape=Path().apply{
                moveTo(w*.5f,1f);lineTo(w-2f,h*.16f);lineTo(w-2f,h*.84f)
                lineTo(w*.5f,h-1f);lineTo(2f,h*.84f);lineTo(2f,h*.16f);close()
            }
            drawPath(shape,Color(0xFFFFCF35))
            drawPath(shape,Color(0xFF171916),style=Stroke(1.3.dp.toPx(),join=StrokeJoin.Round))
        }
        Text(number,Modifier.padding(horizontal=7.dp,vertical=4.dp),color=Color.Black,fontSize=13.sp,
            lineHeight=16.sp,fontWeight=FontWeight.ExtraBold,maxLines=1)
    }
}

@Composable internal fun FuelChevron(left:Boolean){
    val tint=MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(9.dp,12.dp)){
        val x=if(left).8f else .2f
        val middle=Offset(size.width*(1-x),size.height*.5f)
        for(y in listOf(.2f,.8f))drawLine(tint,Offset(size.width*x,size.height*y),middle,2.dp.toPx(),StrokeCap.Round)
    }
}

@Composable internal fun SpeedSign(limit:Int){
    Box(Modifier.size(36.dp).background(Color.White,CircleShape).border(3.dp,Color(0xFFCF3035),CircleShape),
        contentAlignment=Alignment.Center){
        Text(limit.toString(),fontSize=if(limit>=100)12.sp else 14.sp,fontWeight=FontWeight.ExtraBold,color=Color.Black,maxLines=1)
    }
}
