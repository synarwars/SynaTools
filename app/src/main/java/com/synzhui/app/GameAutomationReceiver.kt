package com.synzhui.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

class GameAutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_GAME_START -> {
                val pkg = intent.getStringExtra(EXTRA_PACKAGE)
                if (!pkg.isNullOrBlank()) {
                    context.getSharedPreferences("synzhui_gaming", Context.MODE_PRIVATE)
                        .edit().putString("active_game_package", pkg).apply()
                }
                if (Settings.canDrawOverlays(context)) {
                    val service = Intent(context, PerformanceOverlayService::class.java)
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service) else context.startService(service)
                    }
                }
            }
            ACTION_GAME_STOP -> context.stopService(Intent(context, PerformanceOverlayService::class.java))
        }
    }

    companion object {
        const val ACTION_GAME_START = "com.synzhui.action.GAME_START"
        const val ACTION_GAME_STOP = "com.synzhui.action.GAME_STOP"
        const val EXTRA_PACKAGE = "package_name"
    }
}
