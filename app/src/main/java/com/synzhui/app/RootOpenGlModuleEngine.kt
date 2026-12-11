package com.synzhui.app

import android.content.Context
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class RootOpenGlModuleResult(val moduleId:String,val fileCount:Int,val rebootRequired:Boolean)

/** Creates a reversible Magisk/KernelSU/APatch systemless overlay; never runs ZIP scripts. */
object RootOpenGlModuleEngine {
    private const val MODULE="synzhui_gles_driver"

    fun apply(context:Context,archive:File):RootOpenGlModuleResult {
        val report=DriverBundleAnalyzer.analyze(archive)
        require(report.isStructurallyValid && report.installerType!="Recovery-flashable ZIP"){"Unsafe or recovery-flashable archive"}
        require(report.graphicsApi.contains("OpenGL",true)){"Selected archive does not contain EGL/OpenGL ES files"}
        require(report.architectures.isEmpty()||report.architectures.any{it.contains("arm64-v8a")||it.contains("armeabi-v7a")}){"No supported ARM driver architecture"}
        val staging=File(context.cacheDir,"synzhui_gles_module").apply{deleteRecursively();mkdirs()}
        var copied=0
        ZipFile(archive).use{zip->
            val entries=zip.entries().asSequence().filter{!it.isDirectory}.toList()
            require(entries.size<=DriverBundleAnalyzer.MAX_ENTRIES){"Too many archive entries"}
            for(entry in entries){
                val name=entry.name
                if(!DriverBundleAnalyzer.isSafeArchivePath(name))error("Unsafe archive path: $name")
                val lower=name.lowercase()
                if(lower.startsWith("meta-inf/")||lower.endsWith(".sh")||lower.endsWith("module.prop")||lower.endsWith("readme.txt"))continue
                val destination=mapPath(name)?:continue
                val target=File(staging,destination)
                require(target.canonicalPath.startsWith(staging.canonicalPath+File.separator)){"Archive path escaped module staging"}
                target.parentFile?.mkdirs()
                zip.getInputStream(entry).use{input->target.outputStream().use{out->
                    val buffer=ByteArray(65536);var total=0L
                    while(true){val n=input.read(buffer);if(n<0)break;total+=n;require(total<=512L*1024*1024){"Expanded OpenGL driver exceeds 512 MB"};out.write(buffer,0,n)}
                }}
                copied++
            }
        }
        val libs=staging.walkTopDown().filter{it.isFile&&it.extension.equals("so",true)}.toList()
        require(libs.any{it.name.contains("libegl",true)}&&libs.any{it.name.contains("gles",true)}){"Bundle must include both EGL and GLES native libraries"}
        libs.forEach{lib->
            val h=lib.inputStream().use{it.readNBytes(20)}
            require(h.size>=20&&h[0]==0x7f.toByte()&&h[1]=='E'.code.toByte()&&h[2]=='L'.code.toByte()&&h[3]=='F'.code.toByte()){"Invalid ELF library: ${lib.name}"}
            val machine=(h[18].toInt() and 255) or ((h[19].toInt() and 255) shl 8)
            require(machine==183||machine==40){"Unsupported ELF architecture in ${lib.name}: $machine"}
        }
        File(staging,"module.prop").writeText("id=${'$'}MODULE\nname=SynZhui OpenGL ES Driver\nversion=1.0\nversionCode=1\nauthor=@synarwars\ndescription=Systemless EGL GLES and vendor asset overlay. Reboot required.\n")
        File(staging,"README.txt").writeText("SynZhui OpenGL ES systemless driver overlay\nFiles installed: $copied\nThe archive installer scripts were not executed. This module overlays vendor graphics files device-wide, not per-app. Disable or remove this module to restore stock vendor files.\n")
        val zip=File(context.cacheDir,"synzhui_gles_module.zip")
        ZipOutputStream(zip.outputStream().buffered()).use{out->staging.walkTopDown().filter{it.isFile}.forEach{f->
            out.putNextEntry(ZipEntry(f.relativeTo(staging).invariantSeparatorsPath));f.inputStream().use{it.copyTo(out)};out.closeEntry()
        }}
        staging.deleteRecursively()
        try{
            val path=quote(zip.absolutePath)
            val output=root("""
                set -e
                MOD=/data/adb/modules/${'$'}MODULE
                mkdir -p "${'$'}MOD"
                rm -rf "${'$'}MOD/system"
                unzip -oq $path -d "${'$'}MOD"
                chmod 755 "${'$'}MOD"
                chmod 644 "${'$'}MOD/module.prop"
                echo SYNZHUI_GLES_MODULE_INSTALLED
            """.trimIndent())
            require(output.contains("SYNZHUI_GLES_MODULE_INSTALLED")){"Module install not confirmed: $output"}
        }finally{zip.delete()}
        return RootOpenGlModuleResult(MODULE,copied,true)
    }

    fun restore():String{
        val output=root("rm -rf /data/adb/modules/${'$'}MODULE; echo SYNZHUI_GLES_MODULE_REMOVED")
        require(output.contains("SYNZHUI_GLES_MODULE_REMOVED")){"Could not remove OpenGL module"}
        return output
    }

    private fun mapPath(raw:String):String?{
        val p=raw.trimStart('/')
        return when{
            p.startsWith("system/")->p
            p.startsWith("vendor/")->"system/$p"
            p.startsWith("system_ext/")->"system/$p"
            p.startsWith("product/")->"system/$p"
            p.startsWith("odm/")->"system/$p"
            p.startsWith("lib64/egl/")->"system/vendor/$p"
            p.startsWith("lib/egl/")->"system/vendor/$p"
            p.startsWith("lib64/hw/")->"system/vendor/$p"
            p.startsWith("lib/hw/")->"system/vendor/$p"
            p.startsWith("firmware/")->"system/vendor/$p"
            p.startsWith("etc/")->"system/vendor/$p"
            else->null
        }
    }
    private fun root(command:String):String{
        val p=ProcessBuilder("su","-c",command).redirectErrorStream(true).start()
        val out=p.inputStream.bufferedReader().use{it.readText()};val code=p.waitFor()
        require(code==0){"Root command failed ($code): $out"};return out
    }
    private fun quote(s:String)="'" + s.replace("'","'\\''") + "'"
}
