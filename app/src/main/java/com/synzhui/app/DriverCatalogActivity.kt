package com.synzhui.app
import android.app.*
import android.content.*
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class CatalogAsset(val repo:String,val release:String,val name:String,val url:String,val size:Long,val notes:String)
class DriverCatalogActivity:ComponentActivity(){
    private val lime=Color.rgb(174,239,91);private val silver=Color.rgb(205,211,214);private val dark=Color.rgb(15,17,19)
    private lateinit var list:LinearLayout
    private lateinit var search:EditText
    private var catalogAssets=emptyList<CatalogAsset>()
    private val executor=Executors.newSingleThreadExecutor()
    private val importPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)importBundle(uri)}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);render()}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun render(){
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(dark);setPadding(dp(18),dp(18),dp(18),dp(12))}
        val scroll=ScrollView(this);list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};scroll.addView(list);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)
        text("SYNZHUI / DRIVER CATALOG",20f,true)
        action("Import local ZIP / ADPKG"){importPicker.launch(arrayOf("application/zip","application/octet-stream","*/*"))}
        action("Refresh community releases"){loadCatalog()}
        action("Open private driver library"){showStoredBundles()}
        text("Public GitHub release feeds. GPU compatibility is checked separately; download does not mean the driver is safe to apply.",12f,false)
        search=EditText(this).apply{hint="Search driver, GPU, repository or version";isSingleLine=true;setTextColor(silver);setHintTextColor(Color.GRAY)}
        list.addView(search)
        search.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){renderCatalogAssets()}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        loadCatalog()
    }
    private fun text(s:String,size:Float,bold:Boolean){list.addView(TextView(this).apply{text=s;textSize=size;setTextColor(if(bold)lime else silver);if(bold)typeface=Typeface.DEFAULT_BOLD;setPadding(0,dp(8),0,dp(8))})}
    private fun action(s:String,onClick:()->Unit){list.addView(TextView(this).apply{text=s;textSize=14f;gravity=Gravity.CENTER;setTextColor(dark);setBackgroundColor(lime);setPadding(dp(10),dp(12),dp(10),dp(12));isClickable=true;setOnClickListener{onClick()}},LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})}
    private val repos=listOf("The412Banner/Banners-Turnip","K11MCH1/AdrenoToolsDrivers","whitebelyash/AdrenoToolsDrivers","StevenMXZ/Adreno-Tools-Drivers","MrPurple666/purple-turnip","JimVulkan/Mali-PanVK")
    private fun loadCatalog(){
        list.removeViews(6,(list.childCount-6).coerceAtLeast(0));text("Loading release catalog…",12f,false)
        executor.execute{
            val all=mutableListOf<CatalogAsset>();val errors=mutableListOf<String>()
            repos.forEach{repo->runCatching{
                val conn=(URL("https://api.github.com/repos/$repo/releases?per_page=5").openConnection() as HttpURLConnection).apply{
                    connectTimeout=12000;readTimeout=15000;setRequestProperty("User-Agent","SynZhui-Android");setRequestProperty("Accept","application/vnd.github+json")
                }
                val body=conn.inputStream.bufferedReader().use{it.readText()};conn.disconnect()
                val releases=JSONArray(body)
                for(i in 0 until releases.length()){
                    val rel=releases.getJSONObject(i);val assets=rel.optJSONArray("assets")?:continue
                    for(j in 0 until assets.length()){
                        val a=assets.getJSONObject(j);val name=a.optString("name")
                        if(name.endsWith(".zip",true)||name.endsWith(".adpkg",true)){
                            all+=CatalogAsset(repo,rel.optString("name",rel.optString("tag_name")),name,a.optString("browser_download_url"),a.optLong("size"),rel.optString("body").take(800))
                        }
                    }
                }
            }.onFailure{errors+="$repo: ${it.message}"}}
            runOnUiThread{
                catalogAssets=all
                list.removeViews(6,(list.childCount-6).coerceAtLeast(0))
                if(all.isEmpty())text("No releases could be loaded. Check internet access or use Import local ZIP / ADPKG.",12f,false)
                renderCatalogAssets()
                errors.forEach{text(it,10f,false)}
            }
        }
    }

    private fun renderCatalogAssets(){
        if(!::search.isInitialized)return
        list.removeViews(6,(list.childCount-6).coerceAtLeast(0))
        val q=search.text.toString().trim().lowercase()
        val matches=catalogAssets.filter{q.isBlank()||listOf(it.name,it.repo,it.release,it.notes).any{value->value.lowercase().contains(q)}}
        if(matches.isEmpty()){text(if(catalogAssets.isEmpty())"No driver releases loaded." else "No drivers match your search.",12f,false);return}
        matches.forEach{asset->
            text(asset.name,15f,true)
            text("${asset.repo} · ${asset.release} · ${asset.size/1048576} MB\n${asset.notes}",11f,false)
            action("Download to SynZhui library"){download(asset)}
        }
        text("${matches.size} driver package(s) shown",10f,false)
    }

    private fun showStoredBundles(){
        list.removeViews(6,(list.childCount-6).coerceAtLeast(0))
        search.setText("")
        text("PRIVATE DRIVER LIBRARY",16f,true)
        val dir=File(filesDir,"drivers")
        val files=dir.listFiles()?.filter{it.isFile && (it.name.endsWith(".zip",true)||it.name.endsWith(".adpkg",true))}?.sortedBy{it.name}.orEmpty()
        if(files.isEmpty())text("No imported driver packages yet.",12f,false)
        files.forEach{file->
            text(file.name,14f,true);text("${file.length()/1048576} MB · ${file.absolutePath}",10f,false)
            action("Analyze package"){
                executor.execute{
                    val result=runCatching{DriverBundleAnalyzer.analyze(file)}
                    runOnUiThread{AlertDialog.Builder(this).setTitle(file.name).setMessage(result.fold({"Files: ${it.fileCount}\nGPU: ${it.gpuFamily}\nAPI: ${it.graphicsApi}\nSHA-256: ${it.archiveSha256}\nInstaller: ${it.installerType}\n${it.riskWarnings.joinToString("\n")} "},{it.message?:"Analysis failed"})).setPositiveButton("OK",null).show()}
                }
            }
            action("Patch selected target APK"){startActivity(Intent(this,AppPatchActivity::class.java).putExtra("driver_path",file.absolutePath))}
            action("Delete package"){AlertDialog.Builder(this).setTitle("Delete driver package?").setMessage(file.name).setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->file.delete();showStoredBundles()}.show()}
        }
    }

    private fun download(asset:CatalogAsset){
        val dir=File(filesDir,"drivers").apply{mkdirs()};val target=File(dir,asset.name)
        executor.execute{
            val result=runCatching{
                val c=(URL(asset.url).openConnection() as HttpURLConnection).apply{connectTimeout=15000;readTimeout=30000;setRequestProperty("User-Agent","SynZhui-Android")}
                require(c.responseCode in 200..299){"HTTP ${c.responseCode}"}
                require(c.contentLengthLong<=512L*1024*1024||c.contentLengthLong<0){"Driver archive exceeds 512 MB"}
                c.inputStream.use{input->target.outputStream().use{out->
                    val b=ByteArray(65536);var total=0L
                    while(true){val n=input.read(b);if(n<0)break;total+=n;require(total<=512L*1024*1024){"Download exceeds 512 MB"};out.write(b,0,n)}
                }};c.disconnect()
                DriverBundleAnalyzer.analyze(target)
            }
            runOnUiThread{AlertDialog.Builder(this).setTitle(if(result.isSuccess)"Driver downloaded" else "Download failed").setMessage(result.fold({"Saved: ${target.absolutePath}\nFiles: ${it.fileCount}\nGPU hint: ${it.gpuFamily}\nAPI: ${it.graphicsApi}\nSHA-256: ${it.archiveSha256}"},{it.message?: "Unknown error"})).setPositiveButton("OK",null).show()}
        }
    }
    private fun importBundle(uri:Uri){
        executor.execute{
            val dir=File(filesDir,"drivers").apply{mkdirs()};val name=(uri.lastPathSegment?.substringAfterLast('/')?: "imported-driver.zip").replace(Regex("[^A-Za-z0-9._-]"),"_").take(100)
            val dest=File(dir,name)
            val result=runCatching{
                contentResolver.openInputStream(uri)?.use{input->dest.outputStream().use{out->
                    val b=ByteArray(65536);var total=0L;while(true){val n=input.read(b);if(n<0)break;total+=n;require(total<=512L*1024*1024){"Archive exceeds 512 MB"};out.write(b,0,n)}
                }}?:error("Cannot open selected document")
                DriverBundleAnalyzer.analyze(dest)
            }
            runOnUiThread{AlertDialog.Builder(this).setTitle(if(result.isSuccess)"Bundle imported" else "Import failed").setMessage(result.fold({"Saved in private driver library\nFiles: ${it.fileCount}\nGPU: ${it.gpuFamily}\nAPI: ${it.graphicsApi}\nSHA-256: ${it.archiveSha256}"},{it.message?: "Unknown error"})).setPositiveButton("OK",null).show()}
        }
    }
    override fun onDestroy(){executor.shutdownNow();super.onDestroy()}
}
