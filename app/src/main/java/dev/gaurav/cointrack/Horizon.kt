package dev.gaurav.cointrack

import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/** A landscape confined to the right edge so totals stay on quiet sky. */
@Composable fun Horizon(night: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val w=size.width
        val h=size.height
        val base=if(night) Color(0xff1c2033) else Color(0xffe0f1ef)
        val sky=if(night) listOf(base,Color(0xff47447a),Color(0xff977c9f))
                else listOf(base,Color(0xffffd4b2),Color(0xffffa36e))
        drawRect(Brush.linearGradient(sky,start=Offset(w*.36f,0f),end=Offset(w,h)))
        val sun=Offset(w*.795f,h*.38f)
        val r=minOf(w*.084f,h*.17f)
        val glow=if(night) Color(0xfff2e2b7) else Color(0xfffff6cb)
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha=.33f),Color.Transparent),sun,r*2.45f),r*2.45f,sun)
        for(i in 1..3) drawCircle(glow.copy(alpha=.24f/i),r*(1f+i*.47f),sun,style=Stroke(.8.dp.toPx()))
        drawCircle(Brush.verticalGradient(listOf(Color.White,glow),sun.y-r,sun.y+r),r,sun)
        if(night) for(i in 0..30) {
            val point=Offset(w*(.52f+(i*37%47)/100f),h*(.04f+(i*29%52)/100f))
            if((point-sun).getDistance()>r*1.25f) drawCircle(glow.copy(alpha=.74f),(.5f+(i%3)*.22f).dp.toPx(),point)
        }
        fun ridge(dark: Long,light: Long,block:Path.()->Unit) {
            val path=Path().apply { moveTo(0f,h);block();lineTo(w,h);close() }
            drawPath(path,Color(if(night)dark else light))
        }
        ridge(0xff7770a4,0xffd49983) {
            lineTo(w*.28f,h*.93f);cubicTo(w*.52f,h*.78f,w*.58f,h*.36f,w*.73f,h*.59f)
            cubicTo(w*.88f,h*.74f,w*.93f,h*.31f,w,h*.35f)
        }
        ridge(0xff474d86,0xff948b92) {
            cubicTo(w*.55f,h*.96f,w*.59f,h*.45f,w*.75f,h*.69f)
            cubicTo(w*.82f,h*.76f,w*.94f,h*.54f,w,h*.48f)
        }
        ridge(0xff323c64,0xff507b7c) {
            cubicTo(w*.44f,h,w*.68f,h*.84f,w*.8f,h*.70f)
            cubicTo(w*.87f,h*.62f,w*.94f,h*.73f,w,h*.58f)
        }
        ridge(0xff192c42,0xff255858) {
            cubicTo(w*.54f,h*.96f,w*.74f,h*1.02f,w,h*.67f)
        }
        drawRect(Brush.horizontalGradient(0f to base,.36f to base,.68f to Color.Transparent))
    }
}
