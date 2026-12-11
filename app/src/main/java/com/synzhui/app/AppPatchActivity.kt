package com.synzhui.app
import android.net.Uri
import android.os.Bundle
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.util.concurrent.Executors

class AppPatchActivity:ComponentActivity(){
    private val lime=Color.rgb(174,239,91);private val silver=Color.rgb(205,211,214);private val dark=Color.rgb(15,17,19)
    private val executor=Executors.newSingleThreadExecutor()
    private var driverFile:File?=null
    private var apkFile:File?=null
    private var patchedFile:File?=null
    private var turboEnabled=false
    private lateinit var status:TextView
    private val driverPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)copySelected(uri,true)}
    private val apkPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)copySelected(uri,false)}
    private val outputPicker=registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")){uri->if(uri!=null)savePatched(uri)}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);render()
        intent.getStringExtra("driver_path")?.let{path->File(path).takeIf{it.isFile}?.let{driverFile=it;status.text="Driver selected: "+it.name+"\nSelect the target base APK."}}
    }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun render(){
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(dark);setPadding(dp(18),dp(18),dp(18),dp(12))}
        root.addView(TextView(this).apply{text="SYNZHUI / PATCH APP";textSize=20f;typeface=Typeface.DEFAULT_BOLD;setTextColor(lime)})
        status=TextView(this).apply{text="Select an Adreno Vulkan driver package and a target base APK.";textSize=12f;setTextColor(silver);setPadding(0,dp(12),0,dp(16))}
        root.addView(status)
        fun button(label:String,action:()->Unit){root.addView(TextView(this).apply{text=label;textSize=14f;gravity=android.view.Gravity.CENTER;setTextColor(dark);setBackgroundColor(lime);setPadding(dp(12),dp(14),dp(12),dp(14));isClickable=true;setOnClickListener{action()}},LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})}
        button("Select driver bundle (.zip / .adpkg)"){driverPicker.launch(arrayOf("application/zip","application/octet-stream","*/*"))}
        button("Select target base APK"){apkPicker.launch(arrayOf("application/vnd.android.package-archive","application/octet-stream","*/*"))}
        val turbo=CheckBox(this).apply{text="Enable Adreno turbo profile (experimental)";setTextColor(silver);isChecked=false}
        turbo.setOnCheckedChangeListener{_,checked->turboEnabled=checked}
        root.addView(turbo)
        root.addView(TextView(this).apply{text="Turbo requests maximum Adreno clocks through libadrenotools. Kernel thermal limits remain active; battery use and heat may increase.";textSize=11f;setTextColor(silver);setPadding(0,dp(4),0,dp(10))})
        button("Patch APK with custom Vulkan bootstrap"){patch()}
        button("Remove SynZhui patch / restore APK"){unpatch()}
        button("Back"){finish()}
        root.addView(TextView(this).apply{text="This patcher currently supports 64-bit Adreno Vulkan bundles using libadrenotools. It modifies the selected APK and re-signs it with the existing SynZhui/KaosGFX PKCS12 signing identity. The patched APK signature differs from the original. Back up app data and understand the target app's install/signature requirements before replacing it. Split-APK installation and non-Adreno injection are not included in this single-APK workflow.";textSize=11f;setTextColor(silver);setPadding(0,dp(18),0,0)})
        setContentView(root)
    }
    private fun copySelected(uri:Uri,isDriver:Boolean){
        status.text="Copying and validating selected file…"
        executor.execute{
            val target=File(cacheDir,if(isDriver)"synzhui_selected_driver.zip" else "synzhui_target_base.apk")
            val result=runCatching{
                contentResolver.openInputStream(uri)?.use{input->target.outputStream().use{out->
                    val buffer=ByteArray(65536);var total=0L;val limit=if(isDriver)512L*1024*1024 else 2L*1024*1024*1024
                    while(true){val n=input.read(buffer);if(n<0)break;total+=n;require(total<=limit){"Selected file exceeds the allowed size"};out.write(buffer,0,n)}
                }}?:error("Unable to open selected document")
                if(isDriver){val report=DriverBundleAnalyzer.analyze(target);require(report.isStructurallyValid){"Driver archive failed safety checks"};require(report.gpuFamily.contains("Adreno",true)){"Only Adreno Vulkan bundles are currently supported by this app patcher"};require(report.graphicsApi.contains("Vulkan",true)){"No Vulkan driver was detected"}}
                else require(target.inputStream().use{input->val h=ByteArray(4);input.read(h)==4&&h.contentEquals(byteArrayOf(0x50,0x4b,0x03,0x04))}){"Selected file is not a ZIP-based APK"}
                target
            }
            runOnUiThread{
                if(result.isSuccess){if(isDriver)driverFile=result.getOrThrow() else apkFile=result.getOrThrow();status.text=(if(driverFile!=null)"Driver selected: ${driverFile!!.name}\n" else "")+(if(apkFile!=null)"Target APK selected: ${apkFile!!.name}" else "")}
                else status.text="Selection failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }
    private fun patch(){
        val driver=driverFile;val apk=apkFile
        if(driver==null||apk==null){status.text="Select both a driver package and a target base APK first.";return}
        status.text="Patching APK. Do not close SynZhui…"
        executor.execute{
            val output=File(cacheDir,"synzhui_patched_${System.currentTimeMillis()}.apk")
            val result=runCatching{AppPatchEngine.patchAdrenoApk(this,apk,driver,output,turboEnabled)}
            runOnUiThread{
                if(result.isSuccess){
                    patchedFile=output
                    val summary=result.getOrThrow()
                    status.text="Patch completed for ${summary.packageName}\nInjected: ${summary.injectedDex}\nNative libraries: ${summary.nativeLibraries.size}\nChoose where to save the patched APK."
                    outputPicker.launch(summary.packageName+"_synzhui.apk")
                }else status.text="Patch failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }
    private fun unpatch(){
        val apk=apkFile
        if(apk==null){status.text="Select a previously patched APK first.";return}
        status.text="Removing SynZhui bootstrap and restoring manifest…"
        executor.execute{
            val output=File(cacheDir,"synzhui_restored_"+System.currentTimeMillis()+".apk")
            val result=runCatching{AppPatchEngine.unpatchAdrenoApk(this,apk,output)}
            runOnUiThread{
                if(result.isSuccess){patchedFile=output;status.text="SynZhui patch removed. Export the restored APK.";outputPicker.launch("restored_"+apk.name)}
                else status.text="Unpatch failed: "+(result.exceptionOrNull()?.message?:"unknown error")
            }
        }
    }
    private fun savePatched(uri:Uri){
        val file=patchedFile?:return
        executor.execute{
            val result=runCatching{contentResolver.openOutputStream(uri)?.use{out->file.inputStream().use{it.copyTo(out)}}?:error("Could not create output document")}
            runOnUiThread{status.text=if(result.isSuccess)"Patched APK exported successfully." else "Export failed: ${result.exceptionOrNull()?.message}"}
        }
    }
    override fun onDestroy(){executor.shutdownNow();super.onDestroy()}
}
