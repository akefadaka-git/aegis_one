package org.akefadaka.aegis.ui
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.TextView
object AegisDesign {
 val background=Color.rgb(7,15,28); val surface=Color.rgb(18,32,49); val surfaceRaised=Color.rgb(23,40,61)
 val primary=Color.rgb(91,216,231); val primaryText=Color.rgb(5,23,39); val text=Color.rgb(235,245,255)
 val secondaryText=Color.rgb(165,183,204); val outline=Color.rgb(45,72,96); val success=Color.rgb(72,190,139)
 val warning=Color.rgb(239,184,83); val critical=Color.rgb(255,125,112); val info=Color.rgb(113,205,239)
 fun dp(c:Context,v:Int)=TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,v.toFloat(),c.resources.displayMetrics).toInt()
 fun panel(c:Context,raised:Boolean=false)=GradientDrawable().apply { setColor(if(raised) surfaceRaised else surface); cornerRadius=dp(c,18).toFloat(); setStroke(dp(c,1),outline) }
 fun label(c:Context,value:String,size:Float=14f,color:Int=text,bold:Boolean=false)=TextView(c).apply {
  text=value; textSize=size; setTextColor(color); if(bold) typeface=Typeface.DEFAULT_BOLD
  setPadding(0,dp(c,4),0,dp(c,5)); setLineSpacing(dp(c,2).toFloat(),1f)
 }
}
