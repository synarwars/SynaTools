package com.synzhui.app
import android.app.*
import android.content.*
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import rikka.shizuku.Shizuku
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GamingToolsActivity : ComponentActivity() {
    private val lime=Color.rgb(174,239,91)
    private val silver=Color.rgb(205,211,214)
    private val panel=Color.rgb(32,35,38)
    private lateinit var root:LinearLayout
    private var selectedPackage:String?=null
    private var editorText=""
    private var moduleName="SynZhui-Profile"
    private val openConfig=registerForActivityResult(ActivityResultContracts.OpenDocument()){if(it!=null)readConfig(it)}
    private val saveConfig=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){if(it!=null)writeConfig(it)}
    private val saveModule=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){if(it!=null)writeMagiskModule(it)}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val target=intent.getStringExtra("target_package")
        if(!target.isNullOrBlank()&&intent.getBooleanExtra("open_angle_controls",false)){
            val info=runCatching{packageManager.getApplicationInfo(target,0)}.getOrNull()
            if(info!=null){selectedPackage=target;showAppDetail(AppRow(packageManager.getApplicationLabel(info).toString(),target,info.category==ApplicationInfo.CATEGORY_GAME))}
            else renderHome()
        }else renderHome()
    }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun base(title:String){
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.rgb(15,17,19));setPadding(dp(18),dp(18),dp(18),dp(12))}
        val scroll=ScrollView(this);val c=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};scroll.addView(c)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        c.addView(TextView(this).apply{text="SYNZHUI / $title";textSize=19f;typeface=Typeface.DEFAULT_BOLD;setTextColor(lime);setPadding(0,0,0,dp(16))})
        setContentView(root);addButton("Back to SynZhui"){finish()}
    }
    private fun content()=(root.getChildAt(0) as ScrollView).getChildAt(0) as LinearLayout
    private fun addSection(s:String){content().addView(TextView(this).apply{text=s.uppercase(Locale.ROOT);textSize=11f;letterSpacing=.1f;setTextColor(lime);setPadding(0,dp(15),0,dp(7))})}
    private fun addNote(s:String){content().addView(TextView(this).apply{text=s;textSize=12f;setTextColor(silver);setPadding(0,dp(6),0,dp(9))})}
    private fun addButton(s:String,action:()->Unit){
        val b=TextView(this).apply{text=s;textSize=14f;gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD;setTextColor(Color.rgb(15,17,19));setPadding(dp(12),dp(13),dp(12),dp(13));setBackgroundColor(lime);isClickable=true;isFocusable=true;setOnClickListener{action()}}
        content().addView(b,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)})
    }
    private fun addTile(s:String,d:String,action:()->Unit){
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(13),dp(14),dp(13));setBackgroundColor(panel);isClickable=true;isFocusable=true;setOnClickListener{action()}}
        box.addView(TextView(this).apply{text=s;textSize=16f;typeface=Typeface.DEFAULT_BOLD;setTextColor(lime)})
        box.addView(TextView(this).apply{text=d;textSize=11f;setTextColor(silver);setPadding(0,dp(5),0,0)})
        content().addView(box,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)})
    }
    private fun renderHome(){
        base("GAMING WORKSPACE")
        addSection("Game library & performance")
        addTile("Installed apps / games","Scan launchable apps, launch them and open app details."){showApps()}
        addTile("Per-app performance profile","Android Game Mode and ART speed-profile optimization."){showPerformanceTools()}
        addTile("CPU / RAM telemetry","Read CPU load and memory pressure."){showTelemetry()}
        addTile("Audio controls","Adjust Android media stream volume."){showAudioTools()}
        addTile("CPU / kernel profile","Inspect CPU frequencies and available governors."){showKernelInfo()}
        addTile("Performance overlay","Floating RAM status panel."){toggleOverlay(PerformanceOverlayService::class.java)}
        addTile("Crosshair overlay","Floating crosshair for compatible games."){toggleOverlay(CrosshairOverlayService::class.java)}
        addTile("Crosshair settings","Adjust crosshair size and color."){showCrosshairSettings()}
        addSection("Display / network / configuration")
        addTile("Display tuning","Refresh rate and animation scales."){showDisplayTools()}
        addTile("Gaming DNS","Open Android Private DNS settings."){openPrivateDns()}
        addTile("Game configuration editor","Open, edit and export INI, CFG, JSON or XML text files."){openConfig.launch(arrayOf("text/*","application/json","application/xml","application/octet-stream"))}
        addTile("Magisk module builder","Generate a property-profile module ZIP."){promptModule()}
        addSection("Maintenance / diagnostics")
        addTile("App cache & cleaner","Open app storage pages; clear only SynZhui's cache."){showApps()}
        addTile("System logs","Read recent graphics logcat lines with shell access."){showLogs()}
        addTile("Automation","Tasker, MacroDroid and ADB command examples."){showAutomation()}
        addTile("Permissions & access","Overlay, usage access, notifications and developer settings."){showPermissions()}
    }
    private data class AppRow(val label:String,val pkg:String,val game:Boolean)
    private fun installedApps():List<AppRow> = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        .filter{packageManager.getLaunchIntentForPackage(it.packageName)!=null&&it.packageName!=packageName}
        .map{AppRow(packageManager.getApplicationLabel(it).toString(),it.packageName,it.category==ApplicationInfo.CATEGORY_GAME)}
        .sortedWith(compareByDescending<AppRow>{it.game}.thenBy{it.label.lowercase(Locale.ROOT)})
    private fun showApps(){
        base("APP LIBRARY")
        val apps=runCatching{installedApps()}.getOrDefault(emptyList())
        addNote("Found ${apps.size} launchable apps. Search by app name or package name.")
        val search=EditText(this).apply{
            hint="Search app / package name"
            isSingleLine=true
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(dp(12),dp(10),dp(12),dp(10))
        }
        content().addView(search,LinearLayout.LayoutParams(-1,-2))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content().addView(results,LinearLayout.LayoutParams(-1,-2))
        fun render(query:String){
            results.removeAllViews()
            val q=query.trim().lowercase(Locale.ROOT)
            val matches=apps.filter{q.isBlank()||it.label.lowercase(Locale.ROOT).contains(q)||it.pkg.lowercase(Locale.ROOT).contains(q)}
            if(matches.isEmpty()){
                val empty=TextView(this).apply{text="No matching apps.";setTextColor(Color.LTGRAY);setPadding(0,dp(12),0,dp(12))}
                results.addView(empty)
            }else matches.forEach{app->
                val label=(if(app.game)"🎮 " else "")+app.label
                addSearchResult(results,label,app.pkg){selectedPackage=app.pkg;showAppDetail(app)}
            }
        }
        search.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render(s?.toString().orEmpty())}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        render("")
    }
    private fun addSearchResult(parent:LinearLayout,title:String,subtitle:String,onClick:()->Unit){
        val item=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(dp(12),dp(12),dp(12),dp(12))
            setBackgroundColor(Color.rgb(32,35,38))
            isClickable=true;isFocusable=true;setOnClickListener{onClick()}
        }
        item.addView(TextView(this).apply{text=title;textSize=15f;setTextColor(Color.rgb(174,239,91));typeface=android.graphics.Typeface.DEFAULT_BOLD})
        item.addView(TextView(this).apply{text=subtitle;textSize=11f;setTextColor(Color.LTGRAY);setPadding(0,dp(4),0,0)})
        parent.addView(item,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)})
    }
    private fun showAppDetail(app:AppRow){
        getSharedPreferences("synzhui_gaming",MODE_PRIVATE).edit().putString("active_game_package",app.pkg).apply()
        base("APP PROFILE");addNote("${app.label}\n${app.pkg}")
        addButton("Launch app"){packageManager.getLaunchIntentForPackage(app.pkg)?.let{startActivity(it)}?:toast("No launch activity")}
        addButton("Open Android app info / storage"){startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${app.pkg}")))}
        addButton("Force stop app (Root / Shizuku)"){runPrivileged("am force-stop ${q(app.pkg)}")}
        addButton("Compile app speed-profile (Root / Shizuku)"){runPrivileged("cmd package compile -m speed-profile -f ${q(app.pkg)}")}
        addButton("Send RUNNING_LOW memory trim hint"){runPrivileged("am send-trim-memory ${q(app.pkg)} RUNNING_LOW")}
        addButton("Set ANGLE OpenGL ES for this app"){setAngleFor(app.pkg,true)}
        addButton("Restore native OpenGL ES for this app"){setAngleFor(app.pkg,false)}
        addButton("Android Game Mode settings"){if(Build.VERSION.SDK_INT>=31)runCatching{startActivity(Intent("android.settings.ACTION_GAME_SETTINGS"))}.onFailure{toast("Unavailable")}else toast("Android 12+ required")}
    }
    private fun showPerformanceTools(){
        base("PERFORMANCE");addNote("Select an app first. Game Mode requires Android 12+ and a supported game.")
        addButton("Choose target app"){showApps()}
        addButton("Open Game Mode settings"){runCatching{startActivity(Intent("android.settings.ACTION_GAME_SETTINGS"))}.onFailure{toast("Unavailable")}}
        addButton("ART speed-profile compile selected app"){selectedPackage?.let{runPrivileged("cmd package compile -m speed-profile -f ${q(it)}")}?:toast("Select an app first")}
        addButton("Open Developer Options"){startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))}
    }
    private fun showTelemetry(){
        base("DEVICE TELEMETRY");val mem=ActivityManager.MemoryInfo();(getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
        addNote("CPU load: ${readCpuLoad()?: "Unavailable"}\nRAM total: ${mem.totalMem/1048576} MB\nRAM available: ${mem.availMem/1048576} MB\nRAM threshold: ${mem.threshold/1048576} MB\nLow memory: ${mem.lowMemory}")
        addButton("Refresh telemetry"){showTelemetry()}
    }
    private fun readCpuLoad():String?=runCatching{
        val v=File("/proc/stat").readLines().first().trim().split(Regex("\\s+")).drop(1).map{it.toLong()}
        if(v.size<4)return@runCatching null
        val idle=v[3]+(v.getOrNull(4)?:0);val total=v.sum();val prefs=getPreferences(0)
        val old=prefs.getLong("cpu_total",0);val oldIdle=prefs.getLong("cpu_idle",0)
        prefs.edit().putLong("cpu_total",total).putLong("cpu_idle",idle).apply()
        if(old==0L||total<=old)"Sampling…" else "${(((total-old)-(idle-oldIdle)).toDouble()/(total-old)*100).coerceIn(0.0,100.0).toInt()}%"
    }.getOrNull()
    private fun showDisplayTools(){
        base("DISPLAY TUNING");addNote("Root or Shizuku is required for system-wide changes. Unsupported display overrides are not applied.")
        addButton("Set 60 Hz"){setRefresh(60f)};addButton("Set 90 Hz"){setRefresh(90f)};addButton("Set 120 Hz"){setRefresh(120f)}
        addButton("Restore automatic refresh rate"){runPrivileged("settings delete system peak_refresh_rate; settings delete system min_refresh_rate")}
        addButton("Animation scales OFF"){runPrivileged("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0")}
        addButton("Animation scales 1x"){runPrivileged("settings put global window_animation_scale 1; settings put global transition_animation_scale 1; settings put global animator_duration_scale 1")}
        addButton("Set custom resolution (WIDTHxHEIGHT)"){promptWmSize()}
        addButton("Reset resolution override"){runPrivileged("wm size reset")}
        addButton("Set custom DPI"){promptWmDensity()}
        addButton("Reset DPI override"){runPrivileged("wm density reset")}
        addButton("Open display settings"){startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))}
        addButton("Open Developer Options"){startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))}
    }
    private fun setRefresh(hz:Float){
        val modes=getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY)?.supportedModes?.map{it.refreshRate}?:emptyList()
        if(modes.isNotEmpty()&&modes.none{kotlin.math.abs(it-hz)<2f}){toast("${hz.toInt()} Hz unsupported");return}
        runPrivileged("settings put system peak_refresh_rate $hz; settings put system min_refresh_rate $hz")
    }

    private fun promptWmSize(){
        val e=EditText(this).apply{hint="e.g. 1920x1080"}
        AlertDialog.Builder(this).setTitle("Custom display resolution").setMessage("Enter WIDTHxHEIGHT. Use only a mode supported by your device.").setView(e)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->val v=e.text.toString().trim();if(Regex("^[1-9][0-9]{2,4}x[1-9][0-9]{2,4}$").matches(v))runPrivileged("wm size $v")else toast("Invalid resolution format")}.show()
    }
    private fun promptWmDensity(){
        val e=EditText(this).apply{hint="e.g. 420";inputType=android.text.InputType.TYPE_CLASS_NUMBER}
        AlertDialog.Builder(this).setTitle("Custom display density").setMessage("Enter a DPI value. Reset is available if the screen becomes difficult to use.").setView(e)
            .setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->val v=e.text.toString().toIntOrNull();if(v!=null&&v in 100..1000)runPrivileged("wm density $v")else toast("DPI must be between 100 and 1000")}.show()
    }
    private fun showAudioTools(){
        base("AUDIO CONTROLS")
        val audio=getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        val max=audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
        val current=audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        addNote("Media volume: $current / $max. This controls Android media stream, not hardware amplifier gain.")
        val seek=SeekBar(this).apply{this.max=max;progress=current}
        content().addView(seek,LinearLayout.LayoutParams(-1,-2))
        seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(bar:SeekBar?,value:Int,fromUser:Boolean){if(fromUser)audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC,value,0)}
            override fun onStartTrackingTouch(bar:SeekBar?){}
            override fun onStopTrackingTouch(bar:SeekBar?){audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC,bar?.progress?:current,android.media.AudioManager.FLAG_SHOW_UI)}
        })
        addButton("Open sound settings"){startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))}
    }
    private fun showKernelInfo(){
        base("CPU / KERNEL")
        val cpus=(0..15).mapNotNull{idx->
            val dir=File("/sys/devices/system/cpu/cpu$idx/cpufreq")
            if(!dir.exists())null else{
                val gov=runCatching{File(dir,"scaling_governor").readText().trim()}.getOrDefault("unknown")
                val cur=runCatching{File(dir,"scaling_cur_freq").readText().trim().toLong()/1000}.getOrDefault(0)
                val avail=runCatching{File(dir,"scaling_available_governors").readText().trim()}.getOrDefault("")
                "CPU$idx: $cur MHz · $gov · $avail"
            }
        }
        addNote(if(cpus.isEmpty())"CPU cpufreq sysfs is not readable." else cpus.joinToString("\n"))
        addButton("Set available governor (Root / Shizuku)"){
            val e=EditText(this).apply{hint="schedutil / performance"}
            AlertDialog.Builder(this).setTitle("Governor name").setView(e).setNegativeButton("Cancel",null)
                .setPositiveButton("Apply"){_,_->val gov=e.text.toString().trim();if(gov.matches(Regex("^[A-Za-z0-9_-]{2,32}$")))runPrivileged("for f in /sys/devices/system/cpu/cpu*/cpufreq/scaling_available_governors; do grep -qw '$gov' \"\$f\" || continue; echo '$gov' > \"$(dirname \"\$f\")/scaling_governor\"; done")else toast("Invalid governor")}.show()
        }
        addNote("Governor support varies by kernel. Thermal safeguards remain controlled by the device kernel.")
    }
    private fun showCleaner(){
        base("CACHE CLEANER")
        addNote("Package Manager can trim cached app files. This is not a RAM flush and does not clear app data.")
        addButton("Trim app caches to free 512 MB (Root / Shizuku)"){
            AlertDialog.Builder(this).setTitle("Trim app caches?").setMessage("Android may delete cached files belonging to apps. App data is not erased, but apps may rebuild caches.")
                .setNegativeButton("Cancel",null).setPositiveButton("Trim"){_,_->runPrivileged("pm trim-caches 536870912")}.show()
        }
        addButton("Open Android storage manager"){startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))}
        addButton("Clear SynZhui temporary cache"){
            val bytes=cacheDir.walkTopDown().filter{it.isFile}.sumOf{it.length()}
            cacheDir.listFiles()?.forEach{it.deleteRecursively()}
            toast("Cleared " + (bytes/1024) + " KB")
        }
    }

    private fun openPrivateDns(){
        base("PRIVATE DNS")
        addNote("Private DNS is an Android system-wide setting. Use a provider hostname you trust.")
        addButton("Open Android Private DNS settings"){runCatching{startActivity(Intent(if(Build.VERSION.SDK_INT>=28)"android.settings.PRIVATE_DNS_SETTINGS" else Settings.ACTION_WIRELESS_SETTINGS))}.onFailure{toast("Unavailable")}}
        addButton("Set Private DNS hostname (Root / Shizuku)"){
            val e=EditText(this).apply{hint="dns.google"}
            AlertDialog.Builder(this).setTitle("Private DNS hostname").setView(e).setNegativeButton("Cancel",null)
                .setPositiveButton("Apply"){_,_->val host=e.text.toString().trim();if(host.matches(Regex("^[A-Za-z0-9.-]{1,253}$")))runPrivileged("settings put global private_dns_mode hostname; settings put global private_dns_specifier "+q(host))else toast("Invalid hostname")}.show()
        }
        addButton("Restore Private DNS automatic"){runPrivileged("settings put global private_dns_mode opportunistic; settings delete global private_dns_specifier")}
    }
    private fun setAngleFor(pkg:String,enable:Boolean){
        Thread{
            val result=runCatching{
                val anglePackages=listOf("org.chromium.angle","com.android.angle","com.google.android.angle")
                val anglePackage=anglePackages.firstOrNull{candidate->
                    runCatching{packageManager.getPackageInfo(candidate,0)}.isSuccess
                }
                if(enable){
                    require(anglePackage!=null){
                        "ANGLE runtime is not installed. Install a compatible ANGLE package first; a driver ZIP alone cannot register itself as Android's ANGLE runtime."
                    }
                    val targetInfo=packageManager.getApplicationInfo(pkg,0)
                    val debuggable=(targetInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE)!=0
                    val rootCheck=runCatching{
                        val p=Runtime.getRuntime().exec(arrayOf("su","-c","id"))
                        p.waitFor(5,java.util.concurrent.TimeUnit.SECONDS)&&p.exitValue()==0&&p.inputStream.bufferedReader().use{it.readText()}.contains("uid=0")
                    }.getOrDefault(false)
                    require(debuggable||rootCheck){
                        "Android only permits ANGLE for debuggable apps or with root access. Shizuku shell alone cannot bypass this platform restriction."
                    }
                }
                fun readSetting(key:String):String{
                    val output=executePrivileged("settings get global $key | tail -n 1").trim()
                    return if(output=="null")"" else output
                }
                val packages=readSetting("angle_gl_driver_selection_pkgs").split(',').filter{it.isNotBlank()}.toMutableList()
                val values=readSetting("angle_gl_driver_selection_values").split(',').filter{it.isNotBlank()}.toMutableList()
                while(values.size<packages.size)values.add("native")
                while(values.size>packages.size)values.removeAt(values.lastIndex)
                val index=packages.indexOf(pkg)
                if(enable){
                    if(index>=0)values[index]="angle" else{packages.add(pkg);values.add("angle")}
                }else if(index>=0){packages.removeAt(index);values.removeAt(index)}
                val commands=mutableListOf<String>()
                if(enable)commands+="settings put global angle_debug_package "+q(anglePackage!!)
                if(packages.isEmpty()){
                    commands+="settings delete global angle_gl_driver_selection_pkgs"
                    commands+="settings delete global angle_gl_driver_selection_values"
                    if(!enable)commands+="settings delete global angle_debug_package"
                }else{
                    commands+="settings put global angle_gl_driver_selection_pkgs "+q(packages.joinToString(","))
                    commands+="settings put global angle_gl_driver_selection_values "+q(values.joinToString(","))
                }
                executePrivileged(commands.joinToString("; "))
                if(enable)"ANGLE runtime: $anglePackage\\nTarget: $pkg\\nSelection: angle" else "Target: $pkg\\nSelection: native/default"
            }
            runOnUiThread{AlertDialog.Builder(this).setTitle("OpenGL ES / ANGLE").setMessage(result.getOrElse{"Could not update ANGLE: "+(it.message?:"Root access is required")}).setPositiveButton("OK",null).show()}
        }.start()
    }
    private fun showLogs(){base("GRAPHICS LOGS");addButton("Capture recent graphics logcat"){runPrivileged("logcat -d -t 500 -v time | grep -iE 'vulkan|turnip|mesa|angle|adreno|graphicsenvironment|synzhui' | tail -n 180")};addNote("Read-only log capture. Android may restrict access.")}
    private fun showAutomation(){
        base("AUTOMATION")
        addNote("Tasker / MacroDroid / ADB broadcasts for game sessions:")
        addNote("adb shell am broadcast -a com.synzhui.action.GAME_START --es package_name com.example.game\nadb shell am broadcast -a com.synzhui.action.GAME_STOP")
        addNote("Other shell examples:\nam force-stop PACKAGE\ncmd package compile -m speed-profile -f PACKAGE\npm trim-caches 536870912")
        addButton("Copy GAME_START command"){val clip=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager;clip.setPrimaryClip(android.content.ClipData.newPlainText("SynZhui GAME_START","adb shell am broadcast -a com.synzhui.action.GAME_START --es package_name com.example.game"));toast("Command copied")}
        addButton("Copy GAME_STOP command"){val clip=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager;clip.setPrimaryClip(android.content.ClipData.newPlainText("SynZhui GAME_STOP","adb shell am broadcast -a com.synzhui.action.GAME_STOP"));toast("Command copied")}
    }
    private fun showPermissions(){
        base("PERMISSIONS")
        addButton("Overlay permission"){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
        addButton("Usage access"){startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}
        addButton("Notification settings"){startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))}
        addButton("Developer options"){startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))}
        addButton("Shizuku setup"){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://shizuku.rikka.app/")))}
    }
    private fun showCrosshairSettings(){
        base("CROSSHAIR SETTINGS")
        val prefs=getSharedPreferences("synzhui_crosshair",MODE_PRIVATE)
        val size=prefs.getInt("size",10)
        addNote("Crosshair is a simple overlay. Some games hide overlays or block them in protected modes.")
        val slider=SeekBar(this).apply{max=24;progress=size-4}
        content().addView(slider,LinearLayout.LayoutParams(-1,-2))
        val value=TextView(this).apply{text="Size: $size dp";setTextColor(silver)}
        content().addView(value)
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(bar:SeekBar?,p:Int,fromUser:Boolean){value.text="Size: "+(p+4)+" dp"}
            override fun onStartTrackingTouch(bar:SeekBar?){}
            override fun onStopTrackingTouch(bar:SeekBar?){}
        })
        val colors=listOf("Lime" to Color.rgb(174,239,91),"White" to Color.WHITE,"Red" to Color.RED,"Cyan" to Color.CYAN)
        val group=RadioGroup(this).apply{orientation=RadioGroup.VERTICAL}
        colors.forEachIndexed{index,pair->
            val radio=RadioButton(this).apply{text=pair.first;setTextColor(silver);id=100+index}
            group.addView(radio)
            if(prefs.getInt("color",Color.rgb(174,239,91))==pair.second)group.check(radio.id)
        }
        content().addView(group)
        addButton("Save crosshair appearance"){
            val chosen=colors.getOrNull((group.checkedRadioButtonId-100).coerceAtLeast(0))?.second?:Color.rgb(174,239,91)
            prefs.edit().putInt("size",slider.progress+4).putInt("color",chosen).apply()
            if(CrosshairOverlayService.running){stopService(Intent(this,CrosshairOverlayService::class.java));if(Settings.canDrawOverlays(this))startForegroundService(Intent(this,CrosshairOverlayService::class.java))}
            toast("Crosshair settings saved")
        }
    }
    private fun toggleOverlay(service:Class<out Service>){
        if(!Settings.canDrawOverlays(this)){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")));toast("Grant overlay permission and tap again");return}
        val intent=Intent(this,service)
        if(service==PerformanceOverlayService::class.java){if(PerformanceOverlayService.running)stopService(intent)else if(Build.VERSION.SDK_INT>=26)startForegroundService(intent) else startService(intent)}
        else{if(CrosshairOverlayService.running)stopService(intent)else if(Build.VERSION.SDK_INT>=26)startForegroundService(intent) else startService(intent)}
        toast("Overlay toggle requested")
    }
    private var moduleProps: MutableMap<String,String> = linkedMapOf()
    private fun promptModule(){
        val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),0,dp(16),0)}
        val profile=EditText(this).apply{hint="Profile name"}
        val manufacturer=EditText(this).apply{hint="Manufacturer (optional)"}
        val model=EditText(this).apply{hint="Model (optional)"}
        val device=EditText(this).apply{hint="Device codename (optional)"}
        val fingerprint=EditText(this).apply{hint="Build fingerprint (optional)"}
        listOf(profile,manufacturer,model,device,fingerprint).forEach{form.addView(it)}
        AlertDialog.Builder(this).setTitle("Build Magisk device profile").setMessage("Creates a ZIP only. Verify device identity properties and compatibility before installing.").setView(form)
            .setNegativeButton("Cancel",null).setPositiveButton("Create ZIP"){_,_->
                moduleName=profile.text.toString().ifBlank{"SynZhui-Profile"}
                moduleProps=linkedMapOf(
                    "ro.product.manufacturer" to manufacturer.text.toString().trim(),
                    "ro.product.model" to model.text.toString().trim(),
                    "ro.product.device" to device.text.toString().trim(),
                    "ro.build.fingerprint" to fingerprint.text.toString().trim()
                ).filterValues{it.isNotBlank() && !it.contains('\n') && !it.contains('\r')}.toMutableMap()
                saveModule.launch("synzhui-profile.zip")
            }.show()
    }
    private fun writeMagiskModule(uri:Uri){
        val safe=moduleName.replace(Regex("[^A-Za-z0-9._ -]"),"").take(40).replace(' ','-')
        val props=moduleProps.entries.joinToString("\n"){"${it.key}=${it.value}"}+"\n"
        val mp="id=synzhui_profile\nname=SynZhui Profile\nversion=1.0\nversionCode=1\nauthor=@synarwars\ndescription=Generated by SynZhui; review system.prop before use.\n"
        runCatching{
            contentResolver.openOutputStream(uri)?.use{out->ZipOutputStream(out).use{z->
                fun e(n:String,v:String){z.putNextEntry(ZipEntry(n));z.write(v.toByteArray());z.closeEntry()}
                e("module.prop",mp);e("system.prop",props)
                e("README.txt","# Profile: "+safe+"\nReview system.prop for device compatibility. Remove properties that should not be overridden.\n")
            }}?:error("Cannot create file")
            toast("Magisk profile module ZIP created")
        }.onFailure{toast("Module creation failed: "+(it.message?:"unknown error"))}
    }

    private fun readConfig(uri:Uri){
        runCatching{contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()}?: ""}
            .onSuccess{editorText=it;editConfig(uri.lastPathSegment?.substringAfterLast('/')?:"game-config.txt")}
            .onFailure{toast("Read failed: ${it.message}")}
    }
    private fun editConfig(name:String){
        val input=EditText(this).apply{setText(editorText);typeface=Typeface.MONOSPACE;textSize=12f;minLines=12;gravity=Gravity.TOP;setTextColor(silver);setBackgroundColor(panel)}
        AlertDialog.Builder(this).setTitle(name).setView(input).setNegativeButton("Cancel",null).setNeutralButton("Save As"){_,_->editorText=input.text.toString();saveConfig.launch(name)}.setPositiveButton("Keep editing"){_,_->editorText=input.text.toString();editConfig(name)}.show()
    }
    private fun writeConfig(uri:Uri){runCatching{contentResolver.openOutputStream(uri,"wt")?.bufferedWriter()?.use{it.write(editorText)}?:error("Cannot write")}.onSuccess{toast("Configuration exported")}.onFailure{toast("Save failed: ${it.message}")}}
    private fun executePrivileged(command:String):String {
        if(Shizuku.pingBinder()&&Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED){
            return ShizukuShell.run(this,command)
        }
        val process:java.lang.Process=Runtime.getRuntime().exec(arrayOf("su","-c",command))
        val out=process.inputStream.bufferedReader().use{it.readText()}
        val err=process.errorStream.bufferedReader().use{it.readText()}
        val code=process.waitFor()
        if(code!=0)throw IllegalStateException((err.ifBlank{out}).ifBlank{"Command exit code $code"})
        return (out+"\n"+err).trim()
    }
    private fun runPrivileged(command:String){
        Thread{
            val result=runCatching{executePrivileged(command)}.getOrElse{"No Root/Shizuku shell or command error: "+(it.message?:"unknown error")}
            runOnUiThread{AlertDialog.Builder(this).setTitle("Command result").setMessage(result.take(8000)).setPositiveButton("OK",null).show()}
        }.start()
    }
    private fun q(v:String)="'"+v.replace("'","'\\''")+"'"
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
}

class PerformanceOverlayService:Service(){
    companion object{@Volatile var running=false}
    private var wm:WindowManager?=null;private var label:TextView?=null
    private val handler=Handler(Looper.getMainLooper())
    private var previousTotal=0L
    private var previousIdle=0L
    @Volatile private var fpsText="FPS —"
    @Volatile private var fpsQuerying=false
    private var fpsUpdatedAt=0L
    private fun requestFps(){
        val now=System.currentTimeMillis()
        if(fpsQuerying||now-fpsUpdatedAt<3500)return
        val pkg=getSharedPreferences("synzhui_gaming",MODE_PRIVATE).getString("active_game_package",null)?:return
        fpsQuerying=true;fpsUpdatedAt=now
        Thread{
            val result=runCatching{
                val escaped=pkg.replace("'","'\\''")
                val command="P='$escaped'; LAYER=\$(dumpsys SurfaceFlinger --list | grep -F \"\$P\" | head -n 1); if [ -z \"\$LAYER\" ]; then echo NA; else dumpsys SurfaceFlinger --latency \"\$LAYER\" | awk 'NR>1 && $1>0 { if (first==0) first=$1; last=$1; n++ } END { if(n>1 && last>first) printf \"%.0f\", (n-1)*1000000000/(last-first); else print \"NA\" }'; fi"
                if(Shizuku.pingBinder()&&Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED) ShizukuShell.run(this,command)
                else Runtime.getRuntime().exec(arrayOf("su","-c",command)).let{p->val out=p.inputStream.bufferedReader().use{it.readText()};p.waitFor();out}
            }.getOrDefault("NA")
            val fps=result.lineSequence().map{it.trim()}.lastOrNull{it.matches(Regex("[0-9]{1,3}"))}?: "—"
            fpsText="FPS $fps"
            fpsQuerying=false
        }.start()
    }
    private fun cpuLoad():Int?=runCatching{
        val values=File("/proc/stat").readLines().first().trim().split(Regex("\\s+")).drop(1).map{it.toLong()}
        if(values.size<4)return@runCatching null
        val idle=values[3]+(values.getOrNull(4)?:0)
        val total=values.sum()
        val result=if(previousTotal==0L||total<=previousTotal)null else (((total-previousTotal)-(idle-previousIdle)).toDouble()/(total-previousTotal)*100).toInt().coerceIn(0,100)
        previousTotal=total;previousIdle=idle;result
    }.getOrNull()
    private val ticker=object:Runnable{override fun run(){
        val mem=ActivityManager.MemoryInfo();(getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mem)
        val cpu=cpuLoad()?.let{"$it%"} ?: "…"
        requestFps()
        val power=getSystemService(POWER_SERVICE) as PowerManager
        val thermal=when(power.currentThermalStatus){PowerManager.THERMAL_STATUS_NONE->"OK";PowerManager.THERMAL_STATUS_LIGHT->"LIGHT";PowerManager.THERMAL_STATUS_MODERATE->"MOD";PowerManager.THERMAL_STATUS_SEVERE->"SEV";PowerManager.THERMAL_STATUS_CRITICAL->"CRIT";else->"HOT"}
        val battery=registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp=battery?.getIntExtra("temperature",-1)?:-1
        val tempText=if(temp>=0)(temp/10).toString()+"C" else "--"
        label?.text="SYNZ · $fpsText · CPU $cpu · RAM ${mem.availMem/1048576}MB · $thermal · $tempText"
        handler.postDelayed(this,1800)
    }}
    override fun onBind(i:Intent?)=null
    override fun onCreate(){
        super.onCreate();running=true
        if(Build.VERSION.SDK_INT>=26){val nm=getSystemService(NOTIFICATION_SERVICE) as NotificationManager;nm.createNotificationChannel(NotificationChannel("synzhui_overlay","SynZhui overlay",NotificationManager.IMPORTANCE_LOW));startForeground(1201,Notification.Builder(this,"synzhui_overlay").setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("SynZhui performance overlay active").build())}
        if(Settings.canDrawOverlays(this)){
            label=TextView(this).apply{text="SYNZ";textSize=11f;setTextColor(Color.rgb(174,239,91));setBackgroundColor(Color.argb(220,15,17,19));setPadding(12,8,12,8)}
            val p=WindowManager.LayoutParams(-2,-2,if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.END;y=80}
            wm=getSystemService(WINDOW_SERVICE) as WindowManager;wm?.addView(label,p);handler.post(ticker)
        }else stopSelf()
    }
    override fun onDestroy(){running=false;handler.removeCallbacks(ticker);runCatching{wm?.removeView(label)};stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()}
}
class CrosshairOverlayService:Service(){
    companion object{@Volatile var running=false}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private var wm:WindowManager?=null;private var cross:View?=null
    override fun onBind(i:Intent?)=null
    override fun onCreate(){
        super.onCreate();running=true
        if(Build.VERSION.SDK_INT>=26){
            val nm=getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("synzhui_crosshair","SynZhui crosshair",NotificationManager.IMPORTANCE_LOW))
            startForeground(1202,Notification.Builder(this,"synzhui_crosshair").setSmallIcon(android.R.drawable.ic_menu_compass).setContentTitle("SynZhui crosshair active").build())
        }
        if(!Settings.canDrawOverlays(this)){stopSelf();return}
        val prefs=getSharedPreferences("synzhui_crosshair",MODE_PRIVATE)
        cross=object:View(this){
            private val radius=prefs.getInt("size",10).toFloat()
            private val paint=android.graphics.Paint(3).apply{color=prefs.getInt("color",Color.rgb(174,239,91));strokeWidth=2f;style=android.graphics.Paint.Style.STROKE}
            override fun onDraw(c:android.graphics.Canvas){super.onDraw(c);val x=width/2f;val y=height/2f;val r=radius;c.drawLine(x-r*2,y,x-r*.5f,y,paint);c.drawLine(x+r*.5f,y,x+r*2,y,paint);c.drawLine(x,y-r*2,x,y-r*.5f,paint);c.drawLine(x,y+r*.5f,x,y+r*2,paint);c.drawCircle(x,y,2f,paint)}
        }
        val p=WindowManager.LayoutParams(dp(100),dp(100),if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.CENTER}
        wm=getSystemService(WINDOW_SERVICE) as WindowManager;wm?.addView(cross,p)
    }
    override fun onDestroy(){running=false;runCatching{wm?.removeView(cross)};super.onDestroy()}
}
