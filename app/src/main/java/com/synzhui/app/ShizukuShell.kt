package com.synzhui.app

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import rikka.shizuku.Shizuku

object ShizukuShell {
    fun run(context: Context, command: String): String {
        check(Shizuku.pingBinder()) { "Shizuku service is not running" }
        check(Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) { "Shizuku permission is not granted" }
        val args = Shizuku.UserServiceArgs(ComponentName(context, ShellUserService::class.java))
            .daemon(false).processNameSuffix("synzhui_shell").tag("synzhui-shell").version(1)
        val lock = Object()
        var result: String? = null
        var failure: Throwable? = null
        lateinit var connection: ServiceConnection
        connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                Thread {
                    try {
                        val api = ISynZhuiShell.Stub.asInterface(service)
                        result = api.execute(command)
                    } catch (t: Throwable) { failure = t }
                    synchronized(lock) { lock.notifyAll() }
                    runCatching { Shizuku.unbindUserService(args, this, true) }
                }.start()
            }
            override fun onServiceDisconnected(name: ComponentName?) {
                synchronized(lock) { lock.notifyAll() }
            }
        }
        Shizuku.bindUserService(args, connection)
        synchronized(lock) {
            if (result == null && failure == null) lock.wait(30000)
        }
        if (result == null) {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
            throw IllegalStateException(failure?.message ?: "Shizuku shell timed out")
        }
        return result!!
    }
}
