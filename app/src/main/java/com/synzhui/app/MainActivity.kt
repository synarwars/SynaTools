package com.synzhui.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.util.zip.ZipFile

class MainActivity : Activity() {
 private val bg=Color.rgb(15,17,19); private val panel=Color.rgb(34,37,40)
 private val silver=Color.rgb(205,211,216); private val green=Color.rgb(164,225,112)
 private lateinit var root:LinearLayout
 private var archive:Uri?=null; private var archiveName="No driver archive selected"
 private var archiveEntries=emptyList<String>()
 private val picker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null){contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);archive=uri;archiveName=queryName(uri);scanArchive(uri);showPage("Driver Patch")}
 }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);showPage("Home")}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun label(s:String,size:Float,color:Int=silver,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(typeface,Typeface.BOLD);setPadding(dp(4),dp(5),dp(4),dp(5))}
 private fun column()=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(14),dp(18),dp(18));setBackgroundColor(bg)}
 private fun button(s:String,action:()->Unit)=Button(this).apply{text=s;setTextColor(Color.BLACK);setBackgroundColor(green);isAllCaps=false;setOnClickListener{action()}}
 private fun card(title:String,sub:String,action:()->Unit)=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(14),dp(14),dp(14));setBackgroundColor(panel);addView(label(title,18f,silver,true));addView(label(sub,11f,Color.LTGRAY));setOnClickListener{action()}}
 private fun showPage(page:String){
  root=column();val h=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  h.addView(label("SYN",28f,green,true),LinearLayout.LayoutParams(0,-2,1f));h.addView(label(page.uppercase(),11f,silver,true))
  root.addView(h);root.addView(label("SynZhui",27f,silver,true));root.addView(label("created by @synarwars",12f,green));root.addView(label("────────────────────────────────",12f,Color.GRAY))
  when(page){"Home"->home();"Driver Patch"->driverPage();"XTRAS"->extrasPage();"Vulkan","OpenGL ES","Universal"->driverTypePage(page)}
  root.addView(View(this),LinearLayout.LayoutParams(1,0,1f))
  val nav=LinearLayout(this).apply{gravity=Gravity.CENTER}
  listOf("⌂" to "Home","◈" to "Driver Patch","✣" to "XTRAS").forEach{(ic,d)->nav.addView(TextView(this).apply{text=ic;textSize=23f;gravity=Gravity.CENTER;setTextColor(if(d==page)green else silver);setPadding(dp(22),dp(8),dp(22),dp(8));setOnClickListener{showPage(d)}})}
  root.addView(nav);setContentView(root)
 }
 private fun home(){
  root.addView(label("GRAPHICS & SYSTEM TOOLKIT",11f,Color.GRAY,true));val row=LinearLayout(this).apply{orientation=0}
  row.addView(card("Driver Patch","Vulkan • OpenGL ES • Universal"){showPage("Driver Patch")},LinearLayout.LayoutParams(0,dp(124),1f).apply{marginEnd=dp(6)})
  row.addView(card("XTRAS","System utilities and tools"){showPage("XTRAS")},LinearLayout.LayoutParams(0,dp(124),1f).apply{marginStart=dp(6)})
  root.addView(row);root.addView(label("SUPPORT DEVELOPMENT",11f,Color.GRAY,true))
  root.addView(button("Donate  ↗"){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://saweria.co/synarwars")))})
 }
 private fun driverPage(){
  root.addView(label("Choose a graphics driver workflow.",14f))
  root.addView(card("Vulkan Driver","Inspect and prepare Vulkan driver bundles"){showPage("Vulkan")})
  root.addView(card("OpenGL ES Driver","Inspect EGL/GLES libraries and companion files"){showPage("OpenGL ES")})
  root.addView(card("Universal Driver","Inspect vendor-neutral and non-Adreno packages"){showPage("Universal")})
  root.addView(button("Select driver ZIP"){picker.launch(arrayOf("application/zip","application/octet-stream","*/*"))})
  root.addView(label(archiveName,13f,green));root.addView(label("Archive entries detected: ${archiveEntries.size}",12f))
 }
 private fun driverTypePage(type:String){
  root.addView(label("$type DRIVER WORKSPACE",12f,green,true));root.addView(label("Selected: $archiveName",13f))
  root.addView(button("Choose ZIP archive"){picker.launch(arrayOf("application/zip","application/octet-stream","*/*"))})
  root.addView(label("Bundle contents",15f,silver,true))
  val items=archiveEntries.filter{n->val s=n.lowercase();when(type){"Vulkan"->s.endsWith(".so")||s.endsWith(".json")||s.contains("meta")||s.contains("vulkan");"OpenGL ES"->s.contains("egl")||s.contains("gles")||s.endsWith(".so")||s.endsWith(".json");else->s.endsWith(".so")||s.endsWith(".json")||s.contains("meta")||s.contains("firmware")||s.contains("etc/")}}
  root.addView(label(if(items.isEmpty())"No archive entries yet. Select a ZIP to inspect all components." else items.take(80).joinToString("\n"),11f,Color.LTGRAY))
  root.addView(button("Prepare complete bundle"){prepareBundle()})
  root.addView(label("Preparation retains archive paths and companion metadata. Device-specific system placement is not guessed.",11f,Color.GRAY))
 }
 private fun extrasPage(){
  root.addView(label("SYSTEM UTILITIES",12f,green,true))
  root.addView(card("Flush RAM","Request page-cache, dentries and inode cache flush (root required)"){rootCommand("sync; echo 3 > /proc/sys/vm/drop_caches","Flush RAM")})
  root.addView(card("Clear app cache","Open Android application settings"){startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS))})
  root.addView(card("Root status","Check whether a root shell is available"){rootCommand("id","Root status")})
 }
 private fun rootCommand(cmd:String,title:String){Thread{val result=try{val p=ProcessBuilder("su","-c",cmd).redirectErrorStream(true).start();val out=p.inputStream.bufferedReader().use{it.readText()};"$out\nExit code: ${p.waitFor()}"}catch(e:Exception){e.message?:"Root unavailable"};runOnUiThread{AlertDialog.Builder(this).setTitle(title).setMessage(result).setPositiveButton("OK",null).show()}}.start()}
 private fun queryName(uri:Uri)=contentResolver.query(uri,null,null,null,null)?.use{c->val i=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(i>=0&&c.moveToFirst())c.getString(i)else"driver.zip"}?:"driver.zip"
 private fun scanArchive(uri:Uri){archiveEntries=try{val f=File(cacheDir,"scan_driver.zip");contentResolver.openInputStream(uri)?.use{input->f.outputStream().use(input::copyTo)};ZipFile(f).use{z->z.entries().asSequence().map{it.name}.toList()}}catch(e:Exception){Toast.makeText(this,"Cannot read ZIP: ${e.message}",Toast.LENGTH_LONG).show();emptyList()}}
 private fun prepareBundle(){
  val uri=archive?:run{Toast.makeText(this,"Select a driver ZIP first",Toast.LENGTH_SHORT).show();return}
  Thread{try{
   val out=File(filesDir,"prepared/${System.currentTimeMillis()}").apply{mkdirs()};val zf=File(cacheDir,"selected_driver.zip")
   contentResolver.openInputStream(uri)!!.use{input->zf.outputStream().use(input::copyTo)}
   ZipFile(zf).use{z->val es=z.entries();while(es.hasMoreElements()){val e=es.nextElement();val target=File(out,e.name).canonicalFile;require(target.path.startsWith(out.canonicalPath+File.separator)||target==out);if(e.isDirectory)target.mkdirs()else{target.parentFile?.mkdirs();z.getInputStream(e).use{src->target.outputStream().use(src::copyTo)}}}}
   runOnUiThread{AlertDialog.Builder(this).setTitle("Bundle prepared").setMessage("All archive entries extracted with relative paths to:\n${out.absolutePath}").setPositiveButton("OK",null).show()}
  }catch(e:Exception){runOnUiThread{AlertDialog.Builder(this).setTitle("Preparation failed").setMessage(e.message).setPositiveButton("OK",null).show()}}}.start()
 }
}