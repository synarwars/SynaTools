package com.synzhui.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.*

class ExtrasActivity:Activity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,24,20,20);setBackgroundColor(Color.rgb(12,14,16))}
        root.addView(TextView(this).apply{text="XTRAS";textSize=26f;setTextColor(Color.LTGRAY)})
        listOf("Game tools","Device information","Graphics diagnostics","Storage tools","System utilities","Module tools").forEach{label->root.addView(Button(this).apply{text=label;setOnClickListener{Toast.makeText(this@ExtrasActivity,label + " integration pending",Toast.LENGTH_SHORT).show()}})}
        setContentView(root)
    }
}
