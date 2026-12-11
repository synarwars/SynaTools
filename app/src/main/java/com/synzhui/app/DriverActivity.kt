package com.synzhui.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.*
import java.util.zip.ZipFile

class DriverActivity : Activity() {
    private var mode="VULKAN"
    private val items= mutableListOf<String>()
    private lateinit var list: LinearLayout
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState); render()}
    private fun render(){
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(18,22,18,12);setBackgroundColor(Color.rgb(12,14,16))}
        root.addView(TextView(this).apply{text="DRIVER PATCH";textSize=24f;setTextColor(Color.LTGRAY)})
        val modes=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        listOf("VULKAN","OPENGL ES","UNIVERSAL").forEach{m->modes.addView(Button(this).apply{text=m;setOnClickListener{mode=m;render()}},LinearLayout.LayoutParams(0,-2,1f))}
        root.addView(modes)
        root.addView(Button(this).apply{text="Import driver bundle";setOnClickListener{val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="application/zip";addCategory(Intent.CATEGORY_OPENABLE)};startActivityForResult(i,40)}})
        root.addView(TextView(this).apply{text="Bundle inspection includes shared libraries, JSON, metadata, XML, firmware, scripts and configuration. Import alone does not install or confirm hardware compatibility.";textSize=12f;setTextColor(Color.LTGRAY)})
        list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        root.addView(ScrollView(this).apply{addView(list)})
        items.forEach{entry->list.addView(TextView(this).apply{text=entry;setTextColor(Color.WHITE);setPadding(8,8,8,8)})}
        setContentView(root)
    }
    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);if(requestCode==40&&resultCode==RESULT_OK){data?.data?.let{inspect(it)}}}
    private fun inspect(uri:Uri){
        try {
            val file=cacheDir.resolve("driver-" + System.currentTimeMillis() + ".zip")
            contentResolver.openInputStream(uri)!!.use{input->file.outputStream().use{input.copyTo(it)}}
            val found= mutableListOf<String>()
            ZipFile(file).use{zip->val entries=zip.entries();while(entries.hasMoreElements()){found.add(entries.nextElement().name)}}
            items.add(0,"[" + mode + "] " + uri.lastPathSegment + "\n" + found.size + " archive entries\n" + found.take(200).joinToString("\n"))
            render()
        } catch(e:Exception) { Toast.makeText(this,"Cannot read archive: " + e.message,Toast.LENGTH_LONG).show() }
    }
}
