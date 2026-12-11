package com.synzhui.app

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class RootZeroPatchResult(val carrier:String,val library:String,val rebootRequired:Boolean)

object RootZeroPatchEngine {
    private const val MODULE="synzhui_vk_driver"
    private const val STATE="/data/adb/synzhui"
    private val validPackage=Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$")

    fun apply(context:Context, packageName:String, archive:File):RootZeroPatchResult {
        require(validPackage.matches(packageName)){"Invalid package name"}
        require(Build.SUPPORTED_ABIS.contains("arm64-v8a")){"Root Vulkan mode requires arm64-v8a"}
        val report=DriverBundleAnalyzer.analyze(archive)
        require(report.isStructurallyValid && report.installerType!="Recovery-flashable ZIP"){"Unsafe or recovery-flashable driver archive"}
        require(report.graphicsApi.contains("Vulkan",true)){"Selected archive has no Vulkan driver"}
        require(report.architectures.isEmpty()||report.architectures.any{it.contains("arm64-v8a")}){"No arm64-v8a driver library"}
        val carrier=resolveCarrier(context)
        val hw=root("getprop ro.hardware.vulkan").trim().ifBlank{root("getprop ro.hardware").trim()}.ifBlank{"adreno"}
            .replace(Regex("[^A-Za-z0-9_.-]"),"")
        require(hw.isNotBlank()){"Cannot determine Vulkan hardware suffix"}
        val icd=extractIcd(archive,File(context.cacheDir,"synzhui_icd.so"))
        val rel=modulePath(File(carrier.second))
        val staging=File(context.cacheDir,"synzhui_vk_module").apply{deleteRecursively();mkdirs()}
        val libDir=File(staging,"system/$rel").apply{mkdirs()}
        icd.copyTo(File(libDir,"vulkan.$hw.so"),true);icd.delete()
        File(staging,"module.prop").writeText("id=${'$'}MODULE\nname=SynZhui Vulkan Root Zero-Patch\nversion=1.0\nversionCode=1\nauthor=@synarwars\ndescription=Per-app GraphicsEnvironment Vulkan driver carrier\n")
        File(staging,"system.prop").writeText("ro.gfx.driver.0=${carrier.first}\n")
        val zip=File(context.cacheDir,"synzhui_vk_module.zip")
        ZipOutputStream(zip.outputStream().buffered()).use{out->staging.walkTopDown().filter{it.isFile}.forEach{f->
            out.putNextEntry(ZipEntry(f.relativeTo(staging).invariantSeparatorsPath));f.inputStream().use{it.copyTo(out)};out.closeEntry()
        }}
        staging.deleteRecursively()
        val pkg=quote(packageName);val carrierPkg=quote(carrier.first);val zipPath=quote(zip.absolutePath)
        val script="""
            set -e
            MOD=/data/adb/modules/$MODULE
            mkdir -p "$STATE/optin"
            if [ ! -f "$STATE/stock_driver_prop" ]; then getprop ro.gfx.driver.0 > "$STATE/stock_driver_prop"; fi
            if [ ! -f "$STATE/optin/$packageName" ]; then
              CUR=$(settings get global updatable_driver_production_opt_in_apps); [ "${'$'}CUR" = null ] && CUR=""
              case ",${'$'}CUR," in *",$packageName,"*) echo preexisting > "$STATE/optin/$packageName";; *) echo added > "$STATE/optin/$packageName";; esac
            fi
            mkdir -p "${'$'}MOD"
            rm -rf "${'$'}MOD/system"
            unzip -oq $zipPath -d "${'$'}MOD"
            chmod 755 "${'$'}MOD"; chmod 644 "${'$'}MOD/module.prop" "${'$'}MOD/system.prop"
            if command -v magisk >/dev/null 2>&1; then magisk resetprop ro.gfx.driver.0 $carrierPkg || true
            elif [ -x /data/adb/ksu/bin/resetprop ]; then /data/adb/ksu/bin/resetprop ro.gfx.driver.0 $carrierPkg || true
            elif [ -x /data/adb/ap/bin/resetprop ]; then /data/adb/ap/bin/resetprop ro.gfx.driver.0 $carrierPkg || true; fi
            CUR=$(settings get global updatable_driver_production_opt_in_apps); [ "${'$'}CUR" = null ] && CUR=""
            case ",${'$'}CUR," in *",$packageName,"*) :;; *) settings put global updatable_driver_production_opt_in_apps "${'$'}{CUR:+${'$'}CUR,}$packageName";; esac
            OUT=$(settings get global updatable_driver_production_opt_out_apps)
            if [ "${'$'}OUT" != null ] && [ -n "${'$'}OUT" ]; then
              NEW=$(printf '%s' "${'$'}OUT" | tr ',' '\\n' | grep -vxF $pkg | tr '\\n' ',' | sed 's/,$//')
              if [ -n "${'$'}NEW" ]; then settings put global updatable_driver_production_opt_out_apps "${'$'}NEW"; else settings delete global updatable_driver_production_opt_out_apps; fi
            fi
            am force-stop $pkg
            echo SYNZHUI_ROOT_APPLY_OK
        """.trimIndent()
        try { require(root(script).contains("SYNZHUI_ROOT_APPLY_OK")){"Root apply did not confirm success"} }
        finally { zip.delete() }
        return RootZeroPatchResult(carrier.first,"vulkan.$hw.so",true)
    }

    fun restore(packageName:String):String {
        require(validPackage.matches(packageName)){"Invalid package name"}
        val pkg=quote(packageName)
        val script="""
            set -e
            CUR=$(settings get global updatable_driver_production_opt_in_apps); [ "${'$'}CUR" = null ] && CUR=""
            NEW=$(printf '%s' "${'$'}CUR" | tr ',' '\\n' | grep -vxF $pkg | tr '\\n' ',' | sed 's/,$//')
            if [ -n "${'$'}NEW" ]; then settings put global updatable_driver_production_opt_in_apps "${'$'}NEW"; else settings delete global updatable_driver_production_opt_in_apps; fi
            if [ -f "$STATE/optin/$packageName" ]; then
              MARK=$(cat "$STATE/optin/$packageName")
              if [ "${'$'}MARK" = preexisting ]; then
                CUR=$(settings get global updatable_driver_production_opt_in_apps); [ "${'$'}CUR" = null ] && CUR=""
                case ",${'$'}CUR," in *",$packageName,"*) :;; *) settings put global updatable_driver_production_opt_in_apps "${'$'}{CUR:+${'$'}CUR,}$packageName";; esac
              fi
              rm -f "$STATE/optin/$packageName"
            fi
            CUR=$(settings get global updatable_driver_production_opt_in_apps)
            if [ "${'$'}CUR" = null ] || [ -z "${'$'}CUR" ]; then
              rm -rf /data/adb/modules/$MODULE
              if [ -f "$STATE/stock_driver_prop" ]; then
                STOCK=$(cat "$STATE/stock_driver_prop")
                if command -v magisk >/dev/null 2>&1; then magisk resetprop ro.gfx.driver.0 "${'$'}STOCK" || true
                elif [ -x /data/adb/ksu/bin/resetprop ]; then /data/adb/ksu/bin/resetprop ro.gfx.driver.0 "${'$'}STOCK" || true
                elif [ -x /data/adb/ap/bin/resetprop ]; then /data/adb/ap/bin/resetprop ro.gfx.driver.0 "${'$'}STOCK" || true; fi
                rm -f "$STATE/stock_driver_prop"
              fi
            fi
            am force-stop $pkg
            echo SYNZHUI_ROOT_RESTORE_OK
        """.trimIndent()
        val output=root(script);require(output.contains("SYNZHUI_ROOT_RESTORE_OK")){"Could not restore stock graphics driver: $output"}
        return output
    }

    private fun resolveCarrier(context:Context):Pair<String,String>{
        val pm=context.packageManager
        val preferred=listOf("com.google.android.apps.wellbeing","com.google.android.tts","com.google.android.gms","com.google.android.ext.services")
        val installed=pm.getInstalledPackages(PackageManager.MATCH_SYSTEM_ONLY or PackageManager.GET_META_DATA)
        val ordered=preferred.mapNotNull{p->installed.firstOrNull{it.packageName==p}}+installed.filter{it.packageName !in preferred}
        for(info in ordered){
            val app=info.applicationInfo?:continue
            val src=app.sourceDir?:continue
            val lib=app.nativeLibraryDir?:continue
            if((app.flags and ApplicationInfo.FLAG_SYSTEM)==0||app.targetSdkVersion<26||app.metaData==null||!lib.endsWith("/arm64"))continue
            if(listOf("/system/","/system_ext/","/product/","/vendor/","/odm/").none{src.startsWith(it)})continue
            return info.packageName to lib
        }
        error("No compatible system GraphicsEnvironment carrier with arm64 native libraries found")
    }

    private fun modulePath(nativeDir:File):String{
        val p=nativeDir.absolutePath
        require(p.startsWith("/system/")||p.startsWith("/system_ext/")||p.startsWith("/product/")||p.startsWith("/vendor/")||p.startsWith("/odm/")){"Carrier path is not on a system partition: $p"}
        return when{
            p.startsWith("/system/")->p.removePrefix("/system/")
            else->p.removePrefix("/")
        }
    }

    private fun extractIcd(archive:File,out:File):File{
        ZipFile(archive).use{zip->
            val entries=zip.entries().asSequence().filter{!it.isDirectory}.toList()
            val meta=entries.firstOrNull{it.name.substringAfterLast('/').equals("meta.json",true)}
            val name=meta?.let{runCatching{org.json.JSONObject(zip.getInputStream(it).bufferedReader().use{s->s.readText().take(131072)}).optString("libraryName").takeIf{s->s.isNotBlank()&&s!="null"}}.getOrNull()}
            val e=entries.firstOrNull{name!=null&&it.name.substringAfterLast('/')==File(name).name}
                ?:entries.firstOrNull{it.name.endsWith(".so",true)&&it.name.contains("vulkan",true)}
                ?:entries.firstOrNull{it.name.endsWith(".so",true)&&it.name.contains("freedreno",true)}
                ?:error("Vulkan ICD .so not found")
            zip.getInputStream(e).use{i->out.outputStream().use{i.copyTo(it)}}
        }
        val h=out.inputStream().use{it.readNBytes(20)}
        require(h.size>=20&&h[0]==0x7f.toByte()&&h[1]=='E'.code.toByte()&&h[2]=='L'.code.toByte()&&h[3]=='F'.code.toByte()){"Driver is not an ELF library"}
        val machine=(h[18].toInt() and 255) or ((h[19].toInt() and 255) shl 8)
        require(machine==183){"Driver library is not ARM64 (ELF=$machine)"}
        return out
    }

    private fun root(command:String):String{
        val p=ProcessBuilder("su","-c",command).redirectErrorStream(true).start()
        val output=p.inputStream.bufferedReader().use{it.readText()}
        val code=p.waitFor();require(code==0){"Root command failed ($code): $output"};return output
    }
    private fun quote(s:String)="'" + s.replace("'","'\\''") + "'"
}
