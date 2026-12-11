package com.synzhui.app

import android.content.Context
import android.os.Build
import com.android.apksig.ApkSigner
import com.reandroid.apk.ApkModule
import com.reandroid.archive.ByteInputSource
import com.reandroid.arsc.chunk.xml.AndroidManifestBlock
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.regex.Pattern
import java.util.zip.ZipEntry

data class AppPatchSummary(
    val packageName:String,
    val originalFactory:String?,
    val injectedDex:String,
    val nativeLibraries:List<String>,
    val output:File
)

object AppPatchEngine {
    private const val FACTORY="com.synzhui.bootstrap.SynZhuiAppComponentFactory"
    private const val ORIGINAL_FACTORY_META="com.synzhui.ORIGINAL_FACTORY"
    private const val SIGNING_ALIAS="kaosgfx"
    private const val SIGNING_PASSWORD="kaosgfx"
    private val nativeNames=listOf("libsynzhui_bridge.so","libmain_hook.so","libhook_impl.so","libfile_redirect_hook.so","libgsl_alloc_hook.so")

    fun patchAdrenoApk(context:Context,apkFile:File,driverZip:File,output:File,turbo:Boolean=false):AppPatchSummary {
        require(Build.SUPPORTED_ABIS.contains("arm64-v8a")){"This patcher currently requires arm64-v8a"}
        require(driverZip.length() <= 256L * 1024L * 1024L){"Driver archive is too large for safe in-memory APK injection"}
        val report=DriverBundleAnalyzer.analyze(driverZip)
        require(report.isStructurallyValid){"Driver bundle failed archive safety checks"}
        require(report.installerType != "Recovery-flashable ZIP"){"Recovery installers cannot be injected into an app"}
        require(report.nativeLibraryCount > 0){"Driver bundle contains no native libraries"}
        require(report.architectures.isEmpty() || report.architectures.any{it.contains("arm64-v8a")}){"Driver bundle has no arm64-v8a library"}
        require(report.gpuFamily.contains("Adreno",true)){"This bootstrap currently supports Adreno Vulkan bundles only"}
        require(report.graphicsApi.contains("Vulkan",true)){"Selected package does not contain a detected Vulkan driver"}
        val packageModule=ApkModule.loadApkFile(apkFile)
        val unsigned=File.createTempFile("synzhui_unsigned_",".apk",context.cacheDir)
        try {
            val packageName=packageModule.packageName ?: error("APK package name could not be read")
            val manifest=packageModule.androidManifest ?: error("APK has no AndroidManifest.xml")
            val patched=patchBinaryManifest(manifest.bytes)
            packageModule.add(ByteInputSource(patched.first,"AndroidManifest.xml"))
            packageModule.removeInputSource("assets/synzhui_original_factory.txt")
            packageModule.add(ByteInputSource((patched.third ?: "").toByteArray(Charsets.UTF_8),"assets/synzhui_original_factory.txt"))
            val dexFiles=packageModule.listDexFiles()
            val dexNumber=dexFiles.mapNotNull{dexIndex(it.name)}.maxOrNull()?:0
            val dexName=if(patched.second) dexFiles.maxByOrNull{dexIndex(it.name)?:0}?.name ?: "classes2.dex"
                else if(dexNumber==0)"classes.dex" else "classes${dexNumber+1}.dex"
            if(patched.second) packageModule.removeInputSource(dexName)
            packageModule.removeInputSource("assets/synzhui_bootstrap_dex_name.txt")
            packageModule.add(ByteInputSource(dexName.toByteArray(Charsets.UTF_8),"assets/synzhui_bootstrap_dex_name.txt"))
            val bootstrap=context.assets.open("synzhui_bootstrap.dex").use{it.readBytes()}
            packageModule.add(ByteInputSource(bootstrap,dexName))
            packageModule.removeInputSource("assets/synzhui_driver.zip")
            packageModule.add(ByteInputSource(driverZip.readBytes(),"assets/synzhui_driver.zip"))
            packageModule.removeInputSource("assets/synzhui_driver.sha256")
            packageModule.add(ByteInputSource(sha256(driverZip).toByteArray(Charsets.UTF_8),"assets/synzhui_driver.sha256"))
            packageModule.removeInputSource("assets/synzhui_turbo.flag")
            if(turbo) packageModule.add(ByteInputSource(byteArrayOf(1),"assets/synzhui_turbo.flag"))
            val injected=mutableListOf<String>()
            val nativeDigest=java.security.MessageDigest.getInstance("SHA-256")
            for(name in nativeNames){
                val lib=File(context.applicationInfo.nativeLibraryDir,name)
                require(lib.isFile){"Required native hook is missing: $name"}
                val bytes=lib.readBytes()
                nativeDigest.update(name.toByteArray(Charsets.UTF_8))
                nativeDigest.update(bytes)
                val input=ByteInputSource(bytes,"assets/synzhui_native/$name")
                packageModule.add(input)
                injected+=name
            }
            val nativeHash=nativeDigest.digest().joinToString(""){"%02x".format(it)}
            packageModule.removeInputSource("assets/synzhui_native.sha256")
            packageModule.add(ByteInputSource(nativeHash.toByteArray(Charsets.UTF_8),"assets/synzhui_native.sha256"))
            packageModule.removeDir("META-INF")
            val aligner=com.reandroid.archive.writer.ZipAligner.apkAligner()
            aligner.setFileAlignment(Pattern.compile(".*\\.so$"),16384)
            val writer=packageModule.createApkFileWriter(unsigned)
            writer.zipAligner=aligner
            writer.write()
            writer.close()
            signApk(context,unsigned,output)
            return AppPatchSummary(packageName,patched.third,dexName,injected,output)
        } finally {
            packageModule.close()
            unsigned.delete()
        }
    }

    fun resignSplitApk(context:Context,inputSplit:File,outputSplit:File):String {
        val module=ApkModule.loadApkFile(inputSplit)
        val unsigned=File.createTempFile("synzhui_split_",".apk",context.cacheDir)
        try {
            val packageName=module.packageName ?: error("Split APK package name could not be read")
            module.removeDir("META-INF")
            val aligner=com.reandroid.archive.writer.ZipAligner.apkAligner()
            aligner.setFileAlignment(Pattern.compile(".*\\.so$"),16384)
            val writer=module.createApkFileWriter(unsigned)
            writer.zipAligner=aligner
            writer.write()
            writer.close()
            signApk(context,unsigned,outputSplit)
            return packageName
        } finally {
            module.close()
            unsigned.delete()
        }
    }

    fun unpatchAdrenoApk(context:Context,inputApk:File,outputApk:File):File {
        val module=ApkModule.loadApkFile(inputApk)
        val unsigned=File.createTempFile("synzhui_unpatch_",".apk",context.cacheDir)
        try {
            val manifest=module.androidManifest ?: error("APK has no AndroidManifest.xml")
            val originalFactory=readTextAsset(inputApk,"assets/synzhui_original_factory.txt")
            val dexName=readTextAsset(inputApk,"assets/synzhui_bootstrap_dex_name.txt")
                ?: error("SynZhui bootstrap metadata is missing; this APK is not a supported patched package")
            val restored=unpatchBinaryManifest(manifest.bytes,originalFactory)
            module.add(ByteInputSource(restored,"AndroidManifest.xml"))
            module.removeInputSource(dexName)
            module.removeInputSource("assets/synzhui_driver.zip")
            module.removeInputSource("assets/synzhui_driver.sha256")
            module.removeInputSource("assets/synzhui_native.sha256")
            module.removeInputSource("assets/synzhui_original_factory.txt")
            module.removeInputSource("assets/synzhui_original_extract_native_libs.txt")
            module.removeInputSource("assets/synzhui_bootstrap_dex_name.txt")
            module.removeInputSource("assets/synzhui_turbo.flag")
            nativeNames.forEach{module.removeInputSource("assets/synzhui_native/$it")}
            module.removeDir("META-INF")
            val aligner=com.reandroid.archive.writer.ZipAligner.apkAligner()
            aligner.setFileAlignment(Pattern.compile(".*\\.so$"),16384)
            val writer=module.createApkFileWriter(unsigned)
            writer.zipAligner=aligner
            writer.write()
            writer.close()
            signApk(context,unsigned,outputApk)
            return outputApk
        } finally {
            module.close()
            unsigned.delete()
        }
    }

    private fun sha256(file:File):String {
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use{input->
            val buffer=ByteArray(65536)
            while(true){val count=input.read(buffer);if(count<0)break;digest.update(buffer,0,count)}
        }
        return digest.digest().joinToString(""){"%02x".format(it)}
    }

    private fun readTextAsset(apk:File,path:String):String? {
        return runCatching {
            java.util.zip.ZipFile(apk).use{zip->
                val entry=zip.getEntry(path) ?: return@use null
                zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use{it.readText().take(8192)}
            }
        }.getOrNull()
    }

    private fun unpatchBinaryManifest(bytes:ByteArray,originalFactory:String?):ByteArray {
        val block=AndroidManifestBlock()
        block.readBytes(ByteArrayInputStream(bytes))
        val app=block.applicationElement ?: error("Manifest has no application element")
        app.removeElements { element ->
            if(element.name=="meta-data") {
                val name=element.searchAttributeByResourceId(0x01010003)?:element.searchAttributeByName("name")
                name?.valueAsString==ORIGINAL_FACTORY_META
            } else false
        }
        val factory=app.searchAttributeByResourceId(0x0101057a)?:app.searchAttributeByName("appComponentFactory")
        if(factory!=null) {
            if(!originalFactory.isNullOrBlank()) factory.valueAsString=originalFactory
            else app.removeAttribute(factory)
        }
        block.refreshFull()
        return block.bytes
    }

    private fun patchBinaryManifest(bytes:ByteArray):Triple<ByteArray,Boolean,String?> {
        val block=AndroidManifestBlock()
        block.readBytes(ByteArrayInputStream(bytes))
        val app=block.applicationElement?:error("Manifest has no application element")
        val factoryAttr=app.searchAttributeByResourceId(0x0101057a)?:app.searchAttributeByName("appComponentFactory")
        val currentFactory=factoryAttr?.valueAsString
        val already=currentFactory==FACTORY
        val original=if(already) {
            val iterator=app.recursiveElements()
            var stored:String?=null
            while(iterator.hasNext()){
                val element=iterator.next()
                if(element.name=="meta-data"){
                    val nameAttr=element.searchAttributeByResourceId(0x01010003)?:element.searchAttributeByName("name")
                    if(nameAttr?.valueAsString==ORIGINAL_FACTORY_META){
                        val valueAttr=element.searchAttributeByResourceId(0x01010024)?:element.searchAttributeByName("value")
                        stored=valueAttr?.valueAsString
                    }
                }
            }
            stored
        } else currentFactory
        if(!already && !original.isNullOrBlank()){
            val meta=app.createChildElement("meta-data")
            meta.getOrCreateAndroidAttribute("name",0x01010003).valueAsString=ORIGINAL_FACTORY_META
            meta.getOrCreateAndroidAttribute("value",0x01010024).valueAsString=original
        }
        app.getOrCreateAndroidAttribute("appComponentFactory",0x0101057a).valueAsString=FACTORY
        block.refreshFull()
        return Triple(block.bytes,already,original)
    }

    private fun dexIndex(name:String):Int? {
        if(name=="classes.dex")return 1
        val m=Regex("^classes([0-9]+)\\.dex$").matchEntire(name)?:return null
        return m.groupValues[1].toIntOrNull()
    }

    private fun signApk(context:Context,input:File,output:File){
        val password=SIGNING_PASSWORD.toCharArray()
        val keyStore=KeyStore.getInstance("PKCS12")
        context.assets.open("synzhui_signing.p12").use{keyStore.load(it,password)}
        val key=keyStore.getKey(SIGNING_ALIAS,password) as? PrivateKey?:error("Signing key alias is unavailable")
        val chain=keyStore.getCertificateChain(SIGNING_ALIAS)?.map{it as X509Certificate}
            ?:error("Signing certificate chain is unavailable")
        val signer=ApkSigner.SignerConfig.Builder(SIGNING_ALIAS,key,chain).setMinSdkVersion(29).build()
        output.parentFile?.mkdirs()
        ApkSigner.Builder(listOf(signer))
            .setInputApk(input).setOutputApk(output)
            .setMinSdkVersion(29)
            .setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(true).setV4SigningEnabled(false)
            .setLibraryPageAlignmentBytes(16384)
            .build().sign()
    }
}
