package com.synzhui.app
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import java.util.zip.ZipFile
import java.io.File
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
 private val silver=Color.rgb(205,211,214); private val lime=Color.rgb(174,239,91); private val dark=Color.rgb(15,17,19)
 private lateinit var body:LinearLayout
 private val picker=registerForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null)inspectArchive(u)}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);showHome()}
 private fun base():LinearLayout {
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(dark);setPadding(22,24,22,18)}
  val scroll=ScrollView(this);body=LinearLayout(this).apply{orientation=1};scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val nav=LinearLayout(this).apply{gravity=Gravity.CENTER}
  listOf("⌂","▣","✦","ⓘ").forEachIndexed{i,s->nav.addView(Button(this).apply{text=s;textSize=19f;setTextColor(if(i==0)lime else silver);setBackgroundColor(Color.TRANSPARENT);setOnClickListener{when(i){0->showHome();1->showDrivers();2->showExtras();else->showAbout()}}},LinearLayout.LayoutParams(0,52,1f))}
  root.addView(nav);return root
 }
 private fun heading(s:String){body.addView(TextView(this).apply{text="SynZhui";textSize=32f;setTextColor(silver);setTypeface(null,1)});body.addView(TextView(this).apply{text="created by @synarwars";textSize=13f;setTextColor(lime)});if(s.isNotBlank())body.addView(TextView(this).apply{text=s;textSize=14f;setTextColor(silver);setPadding(0,18,0,16)})}
 private fun note(s:String){body.addView(TextView(this).apply{text=s;textSize=13f;setTextColor(silver);setPadding(0,10,0,14)})}
 private fun action(s:String,f:()->Unit){body.addView(Button(this).apply{text=s;setTextColor(dark);setBackgroundColor(lime);setOnClickListener{f()}},LinearLayout.LayoutParams(-1,-2))}
 private fun card(t:String,d:String,f:()->Unit){val v=LinearLayout(this).apply{orientation=1;setPadding(18,20,18,20);setBackgroundColor(Color.rgb(34,37,40));setOnClickListener{f()}};v.addView(TextView(this).apply{text=t;textSize=20f;setTextColor(lime);setTypeface(null,1)});v.addView(TextView(this).apply{text=d;textSize=13f;setTextColor(silver);setPadding(0,8,0,0)});val p=LinearLayout.LayoutParams(-1,-2);p.bottomMargin=14;body.addView(v,p)}
 private fun showHome(){setContentView(base());heading("Graphics tools & device utilities");val r=LinearLayout(this).apply{orientation=0};listOf("Driver Patch" to "Vulkan, OpenGL ES & universal bundles","XTRAS" to "Device tools and utilities").forEach{(t,d)->r.addView(TextView(this).apply{text="$t\n\n$d";textSize=16f;setTextColor(lime);gravity=Gravity.CENTER;setPadding(12,22,12,22);setBackgroundColor(Color.rgb(34,37,40));setOnClickListener{if(t=="Driver Patch")showDrivers()else showExtras()}},LinearLayout.LayoutParams(0,150,1f))};body.addView(r);action("Donate ↗"){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://saweria.co/synarwars")))}}
 private fun showDrivers(){setContentView(base());heading("DRIVER PATCH / Bundle manager");card("Vulkan Driver","Inspect complete driver archive."){choose()};card("OpenGL ES Driver","Inspect EGL, GLES, HAL and companion files."){choose()};card("Universal Driver","Inspect non-Adreno bundles and architecture metadata."){choose()};action("Select driver archive (.zip / .adpkg)"){choose()};note("This starter build inspects archives only. Device injection is not enabled until a tested device-specific backend exists.")}
 private fun choose(){picker.launch(arrayOf("application/zip","application/octet-stream","*/*"))}
 private fun inspectArchive(u:Uri){val f=File(cacheDir,"driver_bundle.zip");contentResolver.openInputStream(u)?.use{i->f.outputStream().use{i.copyTo(it)}};setContentView(base());heading("DRIVER BUNDLE INSPECTOR");try{ZipFile(f).use{z->val es=z.entries().toList();val so=es.count{it.name.endsWith(".so",true)};val js=es.count{it.name.endsWith(".json",true)};note("Entries: ${es.size}\nNative libraries: $so\nJSON metadata: $js");es.forEach{note((if(it.isDirectory)"DIR " else "FILE ")+it.name)};val m=es.firstOrNull{it.name.substringAfterLast('/').equals("meta.json",true)};if(m!=null){val raw=z.getInputStream(m).bufferedReader().use{it.readText()};note("META.JSON\n"+runCatching{JSONObject(raw).toString(2)}.getOrDefault(raw))}}}catch(e:Exception){note("Archive error: ${e.message}")};action("Choose another archive"){choose()}}
 private fun showExtras(){setContentView(base());heading("XTRAS / Device utilities");card("System overview","Basic Android device information."){note("Android ${android.os.Build.VERSION.RELEASE}\nSDK ${android.os.Build.VERSION.SDK_INT}\nDevice ${android.os.Build.DEVICE}\nModel ${android.os.Build.MODEL}")};card("Storage","Open Android storage settings."){startActivity(Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS))};card("Memory","Runtime memory information."){val m=android.app.ActivityManager.MemoryInfo();(getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(m);note("Available: ${m.availMem/1048576} MB\nLow memory: ${m.lowMemory}")}}
 private fun showAbout(){setContentView(base());heading("ABOUT");note("SynZhui\ncreated by @synarwars\nLauncher: SYNZ\nSilver / Black / Lime");action("Donate"){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://saweria.co/synarwars")))}}
}
