package com.synzhui.app
import android.net.Uri
import android.content.Intent
import android.app.PendingIntent
import android.app.AlertDialog
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.ApplicationInfo
import android.provider.Settings
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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
    private var splitFiles=mutableListOf<File>()
    private var patchedSplits=mutableListOf<File>()
    private var targetPackage:String?=null
    private var turboEnabled=false
    private var driverGpuFamily=""
    private val driverMode:String by lazy { intent.getStringExtra("driver_mode")?.uppercase() ?: "VULKAN" }
    private var turboControl:CheckBox?=null
    private lateinit var status:TextView
    private val driverPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)copySelected(uri,true)}
    private val apkPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)copySelected(uri,false)}
    private val splitPicker=registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->if(uris.isNotEmpty())copySplitFiles(uris)}
    private val outputPicker=registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")){uri->if(uri!=null)savePatched(uri)}
    private val bundlePicker=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->if(uri!=null)saveBundle(uri)}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);render()
        intent.getStringExtra("driver_path")?.let{path->File(path).takeIf{it.isFile}?.let{file->
            driverFile=file
            status.text="Driver selected: "+file.name+"\nAnalyzing GPU profile…"
            executor.execute{
                val report=runCatching{DriverBundleAnalyzer.analyze(file)}
                runOnUiThread{if(report.isSuccess){driverGpuFamily=report.getOrThrow().gpuFamily;turboControl?.isEnabled=driverGpuFamily.contains("Adreno",true);status.text="Driver selected: "+file.name+" · "+driverGpuFamily+"\nSelect the target base APK."}else status.text="Driver analysis failed: "+(report.exceptionOrNull()?.message?:"unknown error")}
            }
        }}
    }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun render(){
        val isVulkan = driverMode == "VULKAN"
        val isOpenGl = driverMode == "OPENGL_ES"
        val isUniversal = driverMode == "UNIVERSAL"
        val showVulkan = isVulkan || isUniversal
        val showOpenGl = isOpenGl || isUniversal
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(dark);setPadding(dp(18),dp(18),dp(18),dp(12))}
        val scroll=ScrollView(this)
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content.addView(TextView(this).apply{
            text=when(driverMode){"OPENGL_ES"->"SynZhui / OPENGL ES DRIVER";"UNIVERSAL"->"SynZhui / UNIVERSAL DRIVER";else->"SynZhui / VULKAN DRIVER"}
            textSize=20f;typeface=Typeface.DEFAULT_BOLD;setTextColor(lime)
        })
        status=TextView(this).apply{
            text=when(driverMode){"OPENGL_ES"->"Select an OpenGL ES bundle and target app.";"UNIVERSAL"->"Select a compatible non-Adreno driver bundle and target app.";else->"Select a Vulkan driver package and target app."}
            textSize=12f;setTextColor(silver);setPadding(0,dp(12),0,dp(16))
        }
        content.addView(status)
        fun button(label:String,action:()->Unit){content.addView(TextView(this).apply{text=label;textSize=14f;gravity=android.view.Gravity.CENTER;setTextColor(dark);setBackgroundColor(lime);setPadding(dp(12),dp(14),dp(12),dp(14));isClickable=true;isFocusable=true;setOnClickListener{action()}},LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})}
        button("1. Choose installed app / game (search)"){showInstalledApps()}
        button("2. Choose driver from library (search)"){showStoredDrivers()}
        button("Import complete driver bundle (.zip / .adpkg)"){driverPicker.launch(arrayOf("application/zip","application/octet-stream","*/*"))}
        if(showVulkan){
            if(isVulkan){
                button("Select target base APK manually"){apkPicker.launch(arrayOf("application/vnd.android.package-archive","application/octet-stream","*/*"))}
                button("Select split APKs (optional)"){splitPicker.launch(arrayOf("application/vnd.android.package-archive","application/octet-stream","*/*"))}
                val turbo=CheckBox(this).apply{text="Enable Adreno turbo profile (experimental)";setTextColor(silver);isChecked=false;isEnabled=false}
                turboControl=turbo
                turbo.setOnCheckedChangeListener{_,checked->turboEnabled=checked}
                content.addView(turbo)
                content.addView(TextView(this).apply{text="Turbo requests Adreno clock policy through the custom loader. Kernel thermal limits remain active.";textSize=11f;setTextColor(silver);setPadding(0,dp(4),0,dp(10))})
                button("Apply Vulkan driver to selected app (Shizuku / APK patch)"){patch()}
                button("Remove SynZhui patch / restore APK"){unpatch()}
                button("Install patched APK set"){installPatchedSet()}
            }
            button("Apply Vulkan driver per app (Root Zero-Patch)"){applyRootZeroPatch()}
            button("Restore stock Vulkan driver for selected app"){restoreRootZeroPatch()}
        }
        if(showOpenGl){
            button("Install complete OpenGL ES bundle (Root systemless overlay)"){applyOpenGlModule()}
            button("Remove OpenGL ES module / restore stock"){restoreOpenGlModule()}
            button("Configure OpenGL ES per app (ANGLE runtime)"){openAngleForSelectedApp()}
        }
        button("Back"){finish()}
        val explanation=when(driverMode){
            "OPENGL_ES"->"OpenGL ES uses the complete EGL/GLES and supporting asset bundle for a systemless vendor overlay. ANGLE selection is a separate Android runtime option."
            "UNIVERSAL"->"Universal mode is intended for non-Adreno GPU families. Vulkan Root Zero-Patch and OpenGL ES systemless overlay depend on the exact vendor layout and driver ABI. Adreno-only turbo and APK-loader patching are not shown here."
            else->"Vulkan mode provides the Root Zero-Patch workflow and the custom APK patch workflow. The custom APK loader is limited to compatible arm64 driver packages and target apps."
        }
        content.addView(TextView(this).apply{text=explanation;textSize=11f;setTextColor(silver);setPadding(0,dp(18),0,0)})
        scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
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
                if(isDriver){val report=DriverBundleAnalyzer.analyze(target);require(report.isStructurallyValid){"Driver archive failed safety checks"};require(report.installerType!="Recovery-flashable ZIP"){"Recovery installers cannot be injected into an app"};require(when(driverMode){"VULKAN"->report.graphicsApi.contains("Vulkan",true);"OPENGL_ES"->report.graphicsApi.contains("OpenGL",true);else->report.graphicsApi.contains("Vulkan",true)||report.graphicsApi.contains("OpenGL",true)}){"Selected bundle does not match the active driver mode"};require(report.architectures.isEmpty()||report.architectures.any{it.contains("arm64-v8a")||((driverMode=="OPENGL_ES"||driverMode=="UNIVERSAL")&&it.contains("armeabi-v7a"))}){"Driver package has no supported ARM library"};driverGpuFamily=report.gpuFamily}
                else require(target.inputStream().use{input->val h=ByteArray(4);input.read(h)==4&&h.contentEquals(byteArrayOf(0x50,0x4b,0x03,0x04))}){"Selected file is not a ZIP-based APK"}
                target
            }
            runOnUiThread{
                if(result.isSuccess){if(isDriver){driverFile=result.getOrThrow();turboControl?.isEnabled=driverGpuFamily.contains("Adreno",true);if(!driverGpuFamily.contains("Adreno",true)){turboEnabled=false;turboControl?.isChecked=false}}else apkFile=result.getOrThrow();status.text=(if(driverFile!=null)"Driver selected: ${driverFile!!.name} · $driverGpuFamily\n" else "")+(if(apkFile!=null)"Target APK selected: ${apkFile!!.name}" else "")}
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
            val result=runCatching{
                val summary=AppPatchEngine.patchVulkanApk(this,apk,driver,output,turboEnabled)
                val signedSplits=splitFiles.mapIndexed{index,split->
                    val target=File(cacheDir,"synzhui_signed_split_"+index+".apk")
                    val splitPackage=AppPatchEngine.resignSplitApk(this,split,target)
                    require(splitPackage==summary.packageName){"Split package mismatch: $splitPackage"}
                    target
                }
                summary to signedSplits
            }
            runOnUiThread{
                if(result.isSuccess){
                    val (summary,signedSplits)=result.getOrThrow()
                    patchedFile=output;patchedSplits=signedSplits.toMutableList();targetPackage=summary.packageName
                    status.text="Patch completed for ${summary.packageName}\nInjected: ${summary.injectedDex}\nNative libraries: ${summary.nativeLibraries.size}\nRe-signed split APKs: ${signedSplits.size}"
                    if(signedSplits.isEmpty())outputPicker.launch(summary.packageName+"_synzhui.apk") else bundlePicker.launch(summary.packageName+"_synzhui_bundle.zip")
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
            val result=runCatching{
                AppPatchEngine.unpatchAdrenoApk(this,apk,output)
                val signedSplits=splitFiles.mapIndexed{index,split->
                    val target=File(cacheDir,"synzhui_restored_split_"+index+".apk")
                    AppPatchEngine.resignSplitApk(this,split,target)
                    target
                }
                signedSplits
            }
            runOnUiThread{
                if(result.isSuccess){
                    patchedFile=output;patchedSplits=result.getOrThrow().toMutableList()
                    status.text="SynZhui bootstrap removed. APK set is re-signed with the same package identity."
                    if(patchedSplits.isEmpty())outputPicker.launch("restored_"+apk.name) else bundlePicker.launch("restored_package_bundle.zip")
                }else status.text="Unpatch failed: "+(result.exceptionOrNull()?.message?:"unknown error")
            }
        }
    }

    private fun showStoredDrivers(){
        val dir=File(filesDir,"drivers")
        val files=dir.listFiles()?.filter{it.isFile&&(it.name.endsWith(".zip",true)||it.name.endsWith(".adpkg",true))}?.sortedBy{it.name}.orEmpty()
        if(files.isEmpty()){status.text="Driver library is empty. Import a ZIP / ADPKG or download one from Driver Catalog.";return}
        val filtered=files.toMutableList()
        val adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,filtered.map{it.name}.toMutableList())
        val search=EditText(this).apply{hint="Search driver name";isSingleLine=true;setTextColor(silver);setHintTextColor(Color.GRAY)}
        val list=ListView(this).apply{this.adapter=adapter}
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),0);addView(search);addView(list,LinearLayout.LayoutParams(-1,dp(360)))}
        val dialog=AlertDialog.Builder(this).setTitle("Select driver package").setView(content).setNegativeButton("Cancel",null).create()
        list.setOnItemClickListener{_,_,position,_->val file=filtered[position];dialog.dismiss();selectDriverFile(file)}
        search.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                val q=s?.toString()?.trim()?.lowercase().orEmpty()
                filtered.clear();filtered.addAll(files.filter{it.name.lowercase().contains(q)})
                adapter.clear();adapter.addAll(filtered.map{it.name});adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        dialog.show()
    }
    private fun selectDriverFile(file:File){
        status.text="Analyzing ${file.name}…"
        executor.execute{
            val result=runCatching{DriverBundleAnalyzer.analyze(file).also{report->
                require(report.isStructurallyValid){"Driver archive failed safety checks"}
                require(report.installerType!="Recovery-flashable ZIP"){"Recovery-flashable ZIP cannot be injected into an APK"}
                require(report.graphicsApi.contains("Vulkan",true)||report.graphicsApi.contains("OpenGL",true)){"This package contains neither Vulkan nor OpenGL ES files"}
                require(report.architectures.isEmpty()||report.architectures.any{it.contains("arm64-v8a")}){"Driver bundle has no arm64-v8a library"}
            }}
            runOnUiThread{if(result.isSuccess){driverFile=file;driverGpuFamily=result.getOrThrow().gpuFamily;turboControl?.isEnabled=driverGpuFamily.contains("Adreno",true);if(!driverGpuFamily.contains("Adreno",true)){turboEnabled=false;turboControl?.isChecked=false};status.text="Driver selected: ${file.name} · $driverGpuFamily"}else status.text="Driver selection failed: ${result.exceptionOrNull()?.message}"}
        }
    }
    private fun applyOpenGlModule(){
        val driver=driverFile
        if(driver==null){status.text="Choose an OpenGL ES driver bundle first.";return}
        status.text="Preparing systemless OpenGL ES driver module…"
        executor.execute{
            val result=runCatching{RootOpenGlModuleEngine.apply(this,driver)}
            runOnUiThread{
                if(result.isSuccess){
                    val value=result.getOrThrow()
                    status.text="OpenGL ES module staged: ${value.fileCount} files. Reboot required. This vendor overlay is device-wide; use ANGLE for per-app routing."
                    AlertDialog.Builder(this).setTitle("OpenGL ES module staged")
                        .setMessage("Module: ${value.moduleId}\nFiles: ${value.fileCount}\n\nReboot to activate. This installs the supplied vendor EGL/GLES files systemlessly for the device, not just one app. ANGLE remains the per-app GLES selection option.")
                        .setPositiveButton("OK",null).show()
                }else status.text="OpenGL ES module failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }
    private fun restoreOpenGlModule(){
        AlertDialog.Builder(this).setTitle("Restore stock OpenGL ES driver?")
            .setMessage("Remove SynZhui's systemless OpenGL ES overlay. Reboot to return to stock vendor files.")
            .setNegativeButton("Cancel",null).setPositiveButton("Remove"){_,_->
                executor.execute{val result=runCatching{RootOpenGlModuleEngine.restore()};runOnUiThread{
                    status.text=if(result.isSuccess)"OpenGL ES module removed. Reboot to restore stock vendor graphics." else "Removal failed: ${result.exceptionOrNull()?.message}"
                }}
            }.show()
    }
    private fun applyRootZeroPatch(){
        val pkg=targetPackage
        val driver=driverFile
        if(pkg.isNullOrBlank()){status.text="Choose an installed app / game first.";return}
        if(driver==null){status.text="Choose a Vulkan driver bundle first.";return}
        status.text="Applying Root Zero-Patch Vulkan driver to $pkg…"
        executor.execute{
            val result=runCatching{RootZeroPatchEngine.apply(this, pkg, driver)}
            runOnUiThread{
                if(result.isSuccess){
                    val applied=result.getOrThrow()
                    status.text="Root Zero-Patch prepared for $pkg\nCarrier: ${applied.carrier}\nICD: ${applied.library}\nReboot required to mount the systemless driver."
                    AlertDialog.Builder(this).setTitle("Root Zero-Patch staged").setMessage("Target: $pkg\nCarrier: ${applied.carrier}\nDriver: ${applied.library}\n\nReboot Android to activate the systemless Vulkan driver. The target APK was not modified.").setPositiveButton("OK",null).show()
                }else status.text="Root Zero-Patch failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }
    private fun restoreRootZeroPatch(){
        val pkg=targetPackage
        if(pkg.isNullOrBlank()){status.text="Choose an installed app / game first.";return}
        AlertDialog.Builder(this).setTitle("Restore stock Vulkan driver?")
            .setMessage("Remove $pkg from the GraphicsEnvironment custom-driver opt-in list. The SynZhui systemless module is removed when no other opted-in apps remain.")
            .setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->
                status.text="Restoring stock Vulkan driver for $pkg…"
                executor.execute{
                    val result=runCatching{RootZeroPatchEngine.restore(pkg)}
                    runOnUiThread{status.text=if(result.isSuccess)"Stock Vulkan driver restored for $pkg. Reboot if the custom module had already been mounted." else "Restore failed: ${result.exceptionOrNull()?.message}"}
                }
            }.show()
    }
    private fun openAngleForSelectedApp(){
        val pkg=targetPackage
        if(pkg.isNullOrBlank()){status.text="Choose an installed app / game first.";return}
        startActivity(Intent(this,GamingToolsActivity::class.java).putExtra("target_package",pkg).putExtra("open_angle_controls",true))
    }
    private fun showInstalledApps(){
        val apps=runCatching{
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter{it.packageName!=packageName && packageManager.getLaunchIntentForPackage(it.packageName)!=null}
                .sortedBy{packageManager.getApplicationLabel(it).toString().lowercase()}
        }.getOrDefault(emptyList())
        if(apps.isEmpty()){status.text="No launchable installed apps found.";return}
        val names=apps.map{packageManager.getApplicationLabel(it).toString()+" · "+it.packageName}
        val filtered=names.toMutableList()
        val adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,filtered)
        val search=EditText(this).apply{hint="Search app name or package";isSingleLine=true;setTextColor(silver);setHintTextColor(Color.GRAY)}
        val list=ListView(this).apply{this.adapter=adapter}
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(8),dp(18),0);addView(search);addView(list,LinearLayout.LayoutParams(-1,dp(360)))}
        val dialog=AlertDialog.Builder(this).setTitle("Select installed target app").setView(content).setNegativeButton("Cancel",null).create()
        list.setOnItemClickListener{_,_,position,_->val selected=filtered[position];val index=names.indexOf(selected);if(index>=0)copyInstalledApp(apps[index]);dialog.dismiss()}
        search.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                val q=s?.toString()?.trim()?.lowercase().orEmpty()
                filtered.clear();filtered.addAll(names.filter{it.lowercase().contains(q)})
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        dialog.show()
    }
    private fun copyInstalledApp(info:ApplicationInfo){
        status.text="Copying installed APK and split set…"
        executor.execute{
            val result=runCatching{
                val base=File(cacheDir,"synzhui_installed_base.apk")
                File(info.sourceDir).copyTo(base,true)
                val splits=info.splitSourceDirs?.mapIndexed{index,path->
                    val dest=File(cacheDir,"synzhui_installed_split_"+index+".apk")
                    File(path).copyTo(dest,true);dest
                }.orEmpty()
                base to splits
            }
            runOnUiThread{
                if(result.isSuccess){
                    val (base,splits)=result.getOrThrow();apkFile=base;splitFiles=splits.toMutableList();targetPackage=info.packageName
                    status.text="Target selected: "+packageManager.getApplicationLabel(info)+"\nPackage: "+info.packageName+"\nSplit APKs: "+splits.size
                }else status.text="Could not read installed APK: "+(result.exceptionOrNull()?.message?:"unknown error")
            }
        }
    }

    private fun copySplitFiles(uris:List<Uri>){
        status.text="Copying split APK files…"
        executor.execute{
            val result=runCatching{
                val dir=File(cacheDir,"synzhui_splits").apply{mkdirs();listFiles()?.forEach{it.delete()}}
                uris.forEachIndexed{index,uri->
                    val dest=File(dir,"split_"+index+".apk")
                    contentResolver.openInputStream(uri)?.use{input->dest.outputStream().use{out->input.copyTo(out)}}?:error("Cannot read split APK")
                    val header=ByteArray(4);val count=dest.inputStream().use{it.read(header)}
                    require(count==4&&header.contentEquals(byteArrayOf(0x50,0x4b,0x03,0x04))){"A selected split is not an APK"}
                }
                dir.listFiles()?.sortedBy{it.name}.orEmpty()
            }
            runOnUiThread{if(result.isSuccess){splitFiles=result.getOrThrow().toMutableList();status.text="Selected "+splitFiles.size+" split APK file(s)."}else status.text="Split selection failed: "+(result.exceptionOrNull()?.message?:"unknown error")}
        }
    }
    private fun saveBundle(uri:Uri){
        val base=patchedFile?:return
        executor.execute{
            val result=runCatching{
                contentResolver.openOutputStream(uri)?.use{out->ZipOutputStream(out).use{zip->
                    fun add(name:String,file:File){zip.putNextEntry(ZipEntry(name));file.inputStream().use{it.copyTo(zip)};zip.closeEntry()}
                    add("base.apk",base)
                    patchedSplits.forEachIndexed{index,file->add("split_"+index+".apk",file)}
                    zip.putNextEntry(ZipEntry("INSTALL.txt"))
                    zip.write("Install all APKs together as a single package session. Do not install split APKs individually.\n".toByteArray())
                    zip.closeEntry()
                }}?:error("Cannot create bundle output")
            }
            runOnUiThread{status.text=if(result.isSuccess)"Patched base and split APK bundle exported." else "Bundle export failed: "+(result.exceptionOrNull()?.message?:"unknown error")}
        }
    }
    private fun installPatchedSet(){
        val base=patchedFile
        if(base==null){status.text="Patch a base APK first.";return}
        if(android.os.Build.VERSION.SDK_INT>=26&&!packageManager.canRequestPackageInstalls()){
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:$packageName")))
            status.text="Allow SynZhui to install packages, then tap Install patched APK set again."
            return
        }
        AlertDialog.Builder(this).setTitle("Install patched app?")
            .setMessage("The patch is signed with the SynZhui signing identity. If the original app is installed with a different signature, Android will reject the update. Back up its data first; you may need to uninstall the original before installing this patched package.")
            .setNegativeButton("Cancel",null).setPositiveButton("Continue"){_,_->performInstall(base)}.show()
    }
    private fun performInstall(base:File){
        executor.execute{
            val result=runCatching{
                val installer=packageManager.packageInstaller
                val params=PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                targetPackage?.let{params.setAppPackageName(it)}
                val id=installer.createSession(params)
                try{
                    installer.openSession(id).use{session->
                        val all=listOf(base)+patchedSplits
                        all.forEachIndexed{index,file->
                            val name=if(index==0)"base.apk" else "split_"+index+".apk"
                            session.openWrite(name,0,file.length()).use{out->file.inputStream().use{it.copyTo(out)};session.fsync(out)}
                        }
                        val callback=Intent(this,PackageInstallResultReceiver::class.java).setAction("com.synzhui.PACKAGE_INSTALL_RESULT")
                        val pending=PendingIntent.getBroadcast(this,id,callback,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                        session.commit(pending.intentSender)
                    }
                    "Install session submitted to Android Package Installer."
                }catch(t:Throwable){runCatching{installer.abandonSession(id)};throw t}
            }
            runOnUiThread{status.text=result.getOrElse{"Install failed: "+(it.message?:"unknown error")}}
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
