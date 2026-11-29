package org.akefadaka.aegis.ui
import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
data class AegisScreen(val view:View,val posture:TextView?=null,val systemResults:TextView?=null,
 val fileResults:TextView?=null,val scanProgress:ProgressBar?=null,val scanStatus:TextView?=null,
 val appResults:TextView?=null,val appProgress:ProgressBar?=null,val appStatus:TextView?=null)
object AegisScreens {
 fun create(c:Context,d:AegisDestination,onSystem:()->Unit,onChoose:()->Unit,onApps:()->Unit,
  onAlarm:()->Unit,onStop:()->Unit,onSettings:()->Unit,onNavigate:(AegisDestination)->Unit):AegisScreen {
  val page=AegisComponents.page(c); var posture:TextView?=null; var system:TextView?=null
  var file:TextView?=null; var scan:ProgressBar?=null; var scanLabel:TextView?=null
  var apps:TextView?=null; var appProgress:ProgressBar?=null; var appLabel:TextView?=null
  page.addView(AegisDesign.label(c,d.title,24f,AegisDesign.text,true))
  page.addView(AegisDesign.label(c,"Private by design • local-first • user controlled",11f,AegisDesign.secondaryText))
  when(d) {
   AegisDestination.DASHBOARD -> {
    val card=AegisComponents.card(c,"DEVICE SECURITY POSTURE","Live Android signals. Unknown is never treated as safe.")
    posture=AegisComponents.status(c,"CHECKING DEVICE…"); card.addView(posture)
    card.addView(AegisDesign.label(c,"A limited posture check cannot certify a device as malware-free.",12f,AegisDesign.secondaryText))
    AegisComponents.addButton(card,"Run system security check",onSystem); AegisComponents.addCard(page,card)
    val shortcuts=AegisComponents.card(c,"SECURITY MODULES","Each module opens a separate screen.")
    listOf(AegisDestination.ANTIVIRUS,AegisDestination.FILE_SCAN,AegisDestination.APP_SECURITY,AegisDestination.SYSTEM,
     AegisDestination.ANTI_THEFT,AegisDestination.PRIVACY,AegisDestination.ENCRYPTION,AegisDestination.SETTINGS).forEach {
      AegisComponents.addButton(shortcuts,it.title) { onNavigate(it) }
    }; AegisComponents.addCard(page,shortcuts)
   }
   AegisDestination.ANTIVIRUS -> {
    val card=AegisComponents.card(c,"PROTECTION STATUS","Local inspection foundation; not a complete antivirus engine.")
    card.addView(AegisDesign.label(c,"No cloud reputation service, continuously updated malware database, or full-device scan is configured. Android sandbox boundaries remain in force.",12f,AegisDesign.secondaryText))
    AegisComponents.addButton(card,"Open malware inspection") { onNavigate(AegisDestination.FILE_SCAN) }
    AegisComponents.addButton(card,"Review installed apps") { onNavigate(AegisDestination.APP_SECURITY) }; AegisComponents.addCard(page,card)
   }
   AegisDestination.FILE_SCAN -> {
    val card=AegisComponents.card(c,"LOCAL FILE INSPECTION","Choose a file using Android's document picker.")
    card.addView(AegisDesign.label(c,"Checks SHA-256, the harmless EICAR test marker, selected file signatures and executable/script indicators. Not a complete malware engine.",12f,AegisDesign.secondaryText))
    AegisComponents.addButton(card,"Choose file to inspect",onChoose); scan=AegisComponents.progress(c)
    scanLabel=AegisComponents.status(c,"Ready — choose a file to begin."); file=AegisDesign.label(c,"No file inspected yet.",12f,AegisDesign.text)
    card.addView(scan); card.addView(scanLabel); card.addView(file); AegisComponents.addCard(page,card)
   }
   AegisDestination.APP_SECURITY -> {
    val card=AegisComponents.card(c,"INSTALLED APP REVIEW","Launcher-visible packages and declared capabilities only.")
    card.addView(AegisDesign.label(c,"Permission and service declarations are review indicators, not malware detections or proof that permissions are granted.",12f,AegisDesign.secondaryText))
    AegisComponents.addButton(card,"Review installed apps",onApps); appProgress=AegisComponents.progress(c)
    appLabel=AegisComponents.status(c,"App review is ready."); apps=AegisDesign.label(c,"App review has not been run.",12f,AegisDesign.text)
    card.addView(appProgress); card.addView(appLabel); card.addView(apps); AegisComponents.addCard(page,card)
   }
   AegisDestination.SYSTEM -> {
    val card=AegisComponents.card(c,"ANDROID SECURITY SIGNALS","Available device posture and configuration checks.")
    AegisComponents.addButton(card,"Refresh system check",onSystem); system=AegisDesign.label(c,"Collecting available signals…",12f,AegisDesign.text)
    card.addView(system); AegisComponents.addButton(card,"Open Android security settings",onSettings); AegisComponents.addCard(page,card)
   }
   AegisDestination.ANTI_THEFT -> {
    val card=AegisComponents.card(c,"USER-CONTROLLED ALARM","Audible only while this app is open.")
    card.addView(AegisDesign.label(c,"No hidden tracking or remote lock/wipe is enabled. Use Android's native device-finding and lock-screen protections.",12f,AegisDesign.secondaryText))
    AegisComponents.addButton(card,"Sound alarm for 10 seconds",onAlarm); AegisComponents.addButton(card,"Stop alarm",onStop)
    AegisComponents.addButton(card,"Open Android security settings",onSettings); AegisComponents.addCard(page,card)
   }
   AegisDestination.HISTORY -> placeholder(c,page,"No security event history has been persisted in this build.")
   AegisDestination.PRIVACY -> placeholder(c,page,"Privacy review will expose only permissions and data flows observable through supported Android APIs.")
   AegisDestination.ENCRYPTION -> placeholder(c,page,"Vault and key management are not yet active. No secure-vault capability is claimed until cryptographic implementation and recovery tests pass.")
   AegisDestination.SETTINGS -> placeholder(c,page,"Settings will be added as functional controls. No inactive switch is presented as active protection.")
   AegisDestination.ABOUT -> placeholder(c,page,"AEGIS ONE local protection foundation. This build does not replace Android platform security or Google Play Protect.")
  }
  return AegisScreen(page,posture,system,file,scan,scanLabel,apps,appProgress,appLabel)
 }
 private fun placeholder(c:Context,page:LinearLayout,message:String) {
  val card=AegisComponents.card(c,"MODULE STATUS"); card.addView(AegisDesign.label(c,message,13f,AegisDesign.secondaryText)); AegisComponents.addCard(page,card)
 }
}
