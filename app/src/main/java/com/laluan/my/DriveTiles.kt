package com.laluan.my

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

internal fun tileColor(type:Advisory)=Color(when(type){
    Advisory.FLOOD,Advisory.CLOSED,Advisory.SPEED->0xFFAF273E
    Advisory.WEATHER,Advisory.GPS,Advisory.WORKS,Advisory.CAMERA,Advisory.RED,Advisory.LIMIT->0xFF994507
    Advisory.TOLL,Advisory.PAID->0xFF6636AA
    Advisory.REST->0xFF00695F
    Advisory.NETWORK->0xFF475366
    else->0xFF055A93
})

@Composable internal fun DriveGlyph(type:Advisory,tint:Color,modifier:Modifier){
    if(type in listOf(Advisory.REST,Advisory.PARKING,Advisory.TOLL,Advisory.PAID)){
        Box(modifier,contentAlignment=Alignment.Center){
            Text(when(type){Advisory.REST->"R&R";Advisory.PARKING->"P";else->"RM"},
                color=tint,fontSize=if(type==Advisory.PARKING)18.sp else 12.sp,lineHeight=15.sp,fontWeight=FontWeight.Black,maxLines=1)
        }
        return
    }
    Canvas(modifier){
        val unit=size.minDimension/24f
        val pen=Stroke(2*unit,cap=StrokeCap.Round)
        fun p(x:Int,y:Int)=Offset(size.width/2+(x-12)*unit,size.height/2+(y-12)*unit)
        fun line(x:Int,y:Int,x2:Int,y2:Int)=drawLine(tint,p(x,y),p(x2,y2),2*unit,StrokeCap.Round)
        fun ring(x:Int,y:Int,r:Int)=drawCircle(tint,unit*r,p(x,y),style=pen)
        when(type){
            Advisory.GPS->{ring(12,12,7);ring(12,12,2);line(12,2,12,5);line(12,19,12,22);line(2,12,5,12);line(19,12,22,12)}
            Advisory.FLOOD,Advisory.WATER->{
                for(y in listOf(13,18))for(i in 0..3)line(2+i*5,y+i%2*2,7+i*5,y+(1-i%2)*2)
                line(12,2,12,6);line(12,9,12,9)
            }
            Advisory.RAIN,Advisory.WEATHER->{
                drawCircle(tint,5*unit,p(12,7));drawCircle(tint,4*unit,p(6,10));drawCircle(tint,4*unit,p(18,10))
                drawRect(tint,p(6,8),Size(12*unit,6*unit))
                if(type==Advisory.RAIN)for(x in listOf(7,12,17))line(x,17,x-2,21)
                else{line(13,14,10,18);line(10,18,14,18);line(14,18,11,22)}
            }
            Advisory.CAMERA,Advisory.RED->{
                drawRoundRect(tint,p(2,6),Size(20*unit,14*unit),CornerRadius(3*unit),style=pen)
                ring(12,13,4);line(9,3,15,3);line(18,9,18,9)
            }
            Advisory.SPEED,Advisory.LIMIT->{ring(12,12,9);line(8,15,16,9);line(7,9,7,9);line(15,15,15,15)}
            Advisory.NETWORK->{for(i in 0..3)line(4+i*5,20,4+i*5,16-i*4);line(3,3,21,21)}
            Advisory.WORKS->{line(2,20,12,3);line(12,3,22,20);line(2,20,22,20);line(12,10,12,13);line(12,16,12,16)}
            else->{ring(12,12,9);line(7,12,17,12)}
        }
    }
}

@Composable internal fun AlertTile(type:Advisory?,text:String,description:String,open:()->Unit){
    Surface(onClick=open,modifier=Modifier.size(48.dp).semantics{contentDescription=description},
        shape=RoundedCornerShape(13.dp),color=type?.let(::tileColor)?:MaterialTheme.colorScheme.surface,
        contentColor=if(type==null)MaterialTheme.colorScheme.primary else Color.White,shadowElevation=3.dp){
        Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
            if(type!=null)DriveGlyph(type,Color.White,Modifier.size(31.dp,22.dp))
            if(text.isNotBlank())Text(text,fontWeight=FontWeight.Bold,fontSize=if(type==null)15.sp else 10.sp,
                lineHeight=13.sp,maxLines=1)
        }
    }
}
