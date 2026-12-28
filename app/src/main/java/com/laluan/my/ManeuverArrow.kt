package com.laluan.my

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.hypot

/** Compose-native high-contrast maneuver glyphs, scaled to the available layout. */
@Composable
internal fun ManeuverArrow(symbol:String,modifier:Modifier=Modifier){
    val description=when(symbol){
        "sharp-left"->"Turn sharply left";"sharp-right"->"Turn sharply right"
        "fork-left"->"Straight or left";"fork-right"->"Straight or right"
        "↰"->"Turn left";"↱"->"Turn right";"↖"->"Bear left";"↗"->"Bear right"
        "↶"->"U-turn";"⟳"->"Roundabout";"◆"->"Destination"
        "⌖"->"Checking location";"↻"->"Recalculating";else->"Straight ahead"
    }
    Canvas(modifier.semantics{contentDescription=description}){ drawManeuver(symbol) }
}

internal fun DrawScope.drawManeuver(symbol:String){
    val side=minOf(size.width,size.height)
    if(side<=0f)return
    withTransform({
        translate((size.width-side)/2,(size.height-side)/2)
        scale(side/64f,side/64f,pivot=Offset.Zero)
    }){
        val stroke=Stroke(width=4.8f,cap=StrokeCap.Round,join=StrokeJoin.Round)
        fun path(draw:Path.()->Unit){drawPath(Path().apply(draw),Color.White,style=stroke)}
        fun line(x:Float,y:Float,x2:Float,y2:Float){drawLine(Color.White,Offset(x,y),Offset(x2,y2),4.8f,StrokeCap.Round)}
        val right=symbol=="↱"||symbol=="↗"
        when(symbol){
            "fork-left","fork-right"->{
                val sign=if(symbol=="fork-right")1f else -1f
                line(32f,55f,32f,9f)
                arrowHead(32f,9f,0f,-1f,stroke)
                path{moveTo(32f,43f);quadraticTo(32f,30f,32f+12f*sign,30f);lineTo(32f+23f*sign,30f)}
                arrowHead(32f+23f*sign,30f,sign,0f,stroke)
            }
            "sharp-left","sharp-right"->{
                val sign=if(symbol=="sharp-right")1f else -1f
                path{moveTo(32f-sign*9f,55f);lineTo(32f-sign*9f,19f);quadraticTo(32f-sign*9f,8f,32f+sign*2f,17f);lineTo(32f+sign*22f,37f)}
                arrowHead(32f+sign*22f,37f,sign,1f,stroke)
            }
            "↰","↱"->{
                val end=if(right)54f else 10f
                path{moveTo(32f,54f);lineTo(32f,32f);quadraticTo(32f,21f,if(right)42f else 22f,21f);lineTo(end,21f)}
                arrowHead(end,21f,if(right)1f else -1f,0f,stroke)
            }
            "↖","↗"->{
                val end=if(right)51f else 13f
                path{moveTo(32f,54f);lineTo(32f,36f);quadraticTo(32f,30f,end,12f)}
                arrowHead(end,12f,if(right)1f else -1f,-1f,stroke)
            }
            "↶"->{path{moveTo(44f,54f);lineTo(44f,26f);cubicTo(44f,6f,18f,6f,18f,26f);lineTo(18f,43f)};arrowHead(18f,43f,0f,1f,stroke)}
            "⟳","↻"->{drawArc(Color.White,40f,290f,false,Offset(13f,13f),Size(38f,38f),style=stroke);arrowHead(48.5f,22.5f,1f,1f,stroke)}
            "⌖"->{drawCircle(Color.White,16f,Offset(32f,32f),style=stroke);line(32f,7f,32f,15f);line(32f,49f,32f,57f);line(7f,32f,15f,32f);line(49f,32f,57f,32f)}
            "◆"->{path{moveTo(32f,11f);lineTo(49f,32f);lineTo(32f,53f);lineTo(15f,32f);close()};drawCircle(Color.White,4f,Offset(32f,32f),style=stroke)}
            else->{line(32f,54f,32f,10f);arrowHead(32f,10f,0f,-1f,stroke)}
        }
    }
}

private fun DrawScope.arrowHead(x:Float,y:Float,dx:Float,dy:Float,stroke:Stroke){
    val length=hypot(dx,dy)
    if(length==0f)return
    val ux=dx/length;val uy=dy/length
    val path=Path().apply{
        moveTo(x-ux*10-uy*7,y-uy*10+ux*7)
        lineTo(x,y)
        lineTo(x-ux*10+uy*7,y-uy*10-ux*7)
    }
    drawPath(path,Color.White,style=stroke)
}
