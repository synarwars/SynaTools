package com.synzhui.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private val silver = Color.rgb(205, 211, 216)
    private val green = Color.rgb(164, 226, 151)
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); home() }
    private fun home() {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL; setPadding(22,38,22,20); setBackgroundColor(Color.rgb(12,14,16)) }
        val logo = TextView(this).apply { text="𝓢𝓨𝓝"; textSize=54f; setTextColor(silver); typeface=Typeface.create("cursive",Typeface.BOLD); gravity=Gravity.CENTER }
        val title = TextView(this).apply { text="SynZhui"; textSize=28f; setTextColor(silver); gravity=Gravity.CENTER; setTypeface(null,Typeface.BOLD) }
        val sub = TextView(this).apply { text="created by @synarwars"; textSize=13f; setTextColor(green); gravity=Gravity.CENTER }
        root.addView(logo); root.addView(title); root.addView(sub)
        val tiles = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER; setPadding(0,48,0,20) }
        tiles.addView(tile("DRIVER PATCH", "Vulkan · OpenGL ES · Universal") { startActivity(Intent(this,DriverActivity::class.java)) }, LinearLayout.LayoutParams(0,190,1f).apply { marginEnd=8 })
        tiles.addView(tile("XTRAS", "Gaming tools & utilities") { startActivity(Intent(this,ExtrasActivity::class.java)) }, LinearLayout.LayoutParams(0,190,1f).apply { marginStart=8 })
        root.addView(tiles)
        root.addView(TextView(this).apply { text="DONATE"; textSize=14f; setTextColor(green); gravity=Gravity.CENTER; setPadding(18,26,18,18); setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://saweria.co/synarwars"))) } })
        setContentView(root)
    }
    private fun tile(name:String, detail:String, action:()->Unit)=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setBackgroundColor(Color.rgb(34,38,41)); setPadding(10,12,10,12); isClickable=true; isFocusable=true; setOnClickListener{action()}
        addView(TextView(this@MainActivity).apply{text=name;textSize=18f;setTextColor(silver);gravity=Gravity.CENTER;setTypeface(null,Typeface.BOLD)})
        addView(TextView(this@MainActivity).apply{text=detail;textSize=11f;setTextColor(green);gravity=Gravity.CENTER;setPadding(2,12,2,0)})
    }
}
