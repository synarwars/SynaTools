package com.synzhui.app

import java.io.BufferedReader
import java.io.InputStreamReader

class ShellUserService : ISynZhuiShell.Stub() {
    override fun execute(command: String): String {
        val process: java.lang.Process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
        val stdout = process.inputStream.bufferedReader().use { it.readText() }
        val stderr = process.errorStream.bufferedReader().use { it.readText() }
        val code = process.waitFor()
        return "exit=$code\n$stdout\n$stderr".trim()
    }
}
