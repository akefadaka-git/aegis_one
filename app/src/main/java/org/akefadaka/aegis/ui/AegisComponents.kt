package org.akefadaka.aegis.ui
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
object AegisComponents {
 fun page(c:Context)=LinearLayout(c).apply { orientation=LinearLayout.VERTICAL; setPadding(AegisDesign.dp(c,18),AegisDesign.dp(c,18),AegisDesign.dp(c,18),AegisDesign.dp(c,24)); setBackgroundColor(AegisDesign.background) }
 fun card(c:Context,title:String,subtitle:String?=null)=LinearLayout(c).apply {
  orientation=LinearLayout.VERTICAL; setPadding(AegisDesign.dp(c,16),AegisDesign.dp(c,15),AegisDesign.dp(c,16),AegisDesign.dp(c,15))
  background=AegisDesign.panel(c,true); elevation=AegisDesign.dp(c,2).toFloat()
  addView(AegisDesign.label(c,title,13f,AegisDesign.info,true))
  if(!subtitle.isNullOrBlank()) addView(AegisDesign.label(c,subtitle,12f,AegisDesign.secondaryText))
 }
 fun addCard(parent:LinearLayout,card:View) { parent.addView(card,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=AegisDesign.dp(parent.context,13) }) }
 fun button(c:Context,label:String,action:()->Unit)=Button(c).apply {
  text=label; isAllCaps=false; textSize=14f; minHeight=AegisDesign.dp(c,48); setTextColor(AegisDesign.primaryText)
  background=GradientDrawable().apply { setColor(AegisDesign.primary); cornerRadius=AegisDesign.dp(c,13).toFloat() }
  setOnClickListener { action() }
 }
 fun addButton(parent:LinearLayout,label:String,action:()->Unit) { parent.addView(button(parent.context,label,action),LinearLayout.LayoutParams(-1,-2).apply { topMargin=AegisDesign.dp(parent.context,7) }) }
 fun status(c:Context,label:String,color:Int=AegisDesign.info)=AegisDesign.label(c,label,12f,color,true).apply {
  gravity=Gravity.CENTER_VERTICAL; setPadding(AegisDesign.dp(c,10),AegisDesign.dp(c,8),AegisDesign.dp(c,10),AegisDesign.dp(c,8))
  background=GradientDrawable().apply { setColor(0x223FAFC4); cornerRadius=AegisDesign.dp(c,10).toFloat() }
 }
 fun progress(c:Context)=ProgressBar(c).apply { isIndeterminate=true; visibility=View.GONE }
}
