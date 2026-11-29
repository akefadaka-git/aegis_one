package org.akefadaka.aegis.ui
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
enum class AegisDestination(val title:String,val shortLabel:String) {
 DASHBOARD("Security dashboard","Home"), ANTIVIRUS("Antivirus","Protect"), FILE_SCAN("Malware inspection","Scan"),
 APP_SECURITY("App security","Apps"), SYSTEM("System security","System"), ANTI_THEFT("Anti-theft","Alarm"),
 HISTORY("Security history","History"), PRIVACY("Privacy review","Privacy"), ENCRYPTION("Encryption & vault","Vault"),
 SETTINGS("Settings","Settings"), ABOUT("About & help","About")
}
class AegisAppShell(context:Context,private val navigate:(AegisDestination)->Unit):LinearLayout(context) {
 val destinationContainer=FrameLayout(context)
 private val tablet=resources.configuration.screenWidthDp>=600
 init {
  orientation=if(tablet) HORIZONTAL else VERTICAL; setBackgroundColor(AegisDesign.background)
  val main=LinearLayout(context).apply { orientation=VERTICAL; setBackgroundColor(AegisDesign.background) }
  main.addView(header(),LinearLayout.LayoutParams(-1,AegisDesign.dp(context,62)))
  main.addView(destinationContainer,LinearLayout.LayoutParams(-1,0,1f))
  if(!tablet) main.addView(bottomBar(),LinearLayout.LayoutParams(-1,AegisDesign.dp(context,62)))
  if(tablet) { addView(sidebar(),LinearLayout.LayoutParams(AegisDesign.dp(context,190),-1)); addView(main,LinearLayout.LayoutParams(0,-1,1f)) }
  else addView(main,LinearLayout.LayoutParams(-1,-1))
 }
 private fun header():View=LinearLayout(context).apply {
  orientation=HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(AegisDesign.dp(context,16),0,AegisDesign.dp(context,12),0); setBackgroundColor(AegisDesign.surface)
  addView(AegisDesign.label(context,"AEGIS ONE",18f,AegisDesign.text,true),LinearLayout.LayoutParams(0,-2,1f))
  addView(TextView(context).apply { text=if(tablet) "LOCAL-FIRST SECURITY" else "☰"; textSize=if(tablet) 9f else 24f; setTextColor(AegisDesign.primary); gravity=Gravity.CENTER; contentDescription="Open navigation"; setOnClickListener { showMenu(this) } },LinearLayout.LayoutParams(AegisDesign.dp(context,52),-1))
 }
 private fun bottomBar():View=LinearLayout(context).apply {
  orientation=HORIZONTAL; gravity=Gravity.CENTER; setBackgroundColor(AegisDesign.surface)
  listOf(AegisDestination.DASHBOARD,AegisDestination.FILE_SCAN,AegisDestination.APP_SECURITY,AegisDestination.SYSTEM).forEach { addView(navItem(it),LinearLayout.LayoutParams(0,-1,1f)) }
 }
 private fun sidebar():View=LinearLayout(context).apply {
  orientation=VERTICAL; setPadding(AegisDesign.dp(context,10),AegisDesign.dp(context,16),AegisDesign.dp(context,10),AegisDesign.dp(context,12)); setBackgroundColor(AegisDesign.surface)
  addView(AegisDesign.label(context,"SECURITY CENTER",10f,AegisDesign.secondaryText,true))
  AegisDestination.values().forEach { addView(navItem(it)) }
  addView(AegisDesign.label(context,"LOCAL • USER CONTROLLED",9f,AegisDesign.secondaryText).apply { setPadding(4,AegisDesign.dp(context,16),4,4) })
 }
 private fun navItem(d:AegisDestination):View=TextView(context).apply {
  text=d.shortLabel; textSize=12f; gravity=Gravity.CENTER; setTextColor(AegisDesign.text)
  setPadding(AegisDesign.dp(context,5),AegisDesign.dp(context,10),AegisDesign.dp(context,5),AegisDesign.dp(context,10))
  isFocusable=true; contentDescription="Open "+d.title; setOnClickListener { navigate(d) }
 }
 private fun showMenu(anchor:View) {
  val popup=PopupMenu(context,anchor)
  AegisDestination.values().forEachIndexed { index,d -> popup.menu.add(0,index,index,d.title) }
  popup.setOnMenuItemClickListener { item -> AegisDestination.values().getOrNull(item.itemId)?.let(navigate); true }; popup.show()
 }
}
