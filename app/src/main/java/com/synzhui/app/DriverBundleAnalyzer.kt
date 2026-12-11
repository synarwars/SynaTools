package com.synzhui.app

import org.json.JSONObject
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.zip.ZipFile
import java.security.MessageDigest

data class DriverBundleEntry(val path: String, val size: Long, val kind: String)

data class DriverBundleReport(
    val archiveSha256: String,
    val fileCount: Int,
    val totalBytes: Long,
    val nativeLibraryCount: Int,
    val jsonCount: Int,
    val firmwareCount: Int,
    val xmlCount: Int,
    val scriptCount: Int,
    val gpuFamily: String,
    val graphicsApi: String,
    val architectures: Set<String>,
    val unsafePaths: List<String>,
    val duplicatePaths: List<String>,
    val oversizedEntries: List<String>,
    val metadataPreview: List<Pair<String, String>>,
    val entries: List<DriverBundleEntry>,
    val installerType: String = "Generic ZIP / ADPKG",
    val riskWarnings: List<String> = emptyList()
) {
    val isStructurallyValid: Boolean
        get() = unsafePaths.isEmpty() && duplicatePaths.isEmpty() && oversizedEntries.isEmpty()
}

/**
 * Read-only ZIP/ADPKG inspection. It never installs, replaces, mounts, or executes
 * content from a driver archive.
 */
object DriverBundleAnalyzer {
    const val MAX_ENTRIES = 50_000
    const val MAX_ENTRY_BYTES = 512L * 1024L * 1024L
    const val MAX_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L
    private const val MAX_META_BYTES = 128 * 1024

    fun analyze(file: File): DriverBundleReport {
        require(file.isFile && file.canRead()) { "Selected package is not a readable file." }
        val archiveHash = sha256(file)
        ZipFile(file).use { zip ->
            val all = zip.entries().asSequence().toList()
            require(all.size <= MAX_ENTRIES) { "Archive contains too many entries (${all.size})." }
            val entries = all.filterNot { it.isDirectory }
            val names = entries.map { it.name }
            val unsafe = names.filterNot(::isSafeArchivePath)
            val duplicates = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.toList()
            val oversized = entries.filter { it.size > MAX_ENTRY_BYTES }.map { it.name }
            val totalBytes = entries.fold(0L) { sum, entry ->
                val size = entry.size.coerceAtLeast(0L)
                if (Long.MAX_VALUE - sum < size) Long.MAX_VALUE else sum + size
            }
            val installerEntries = entries.filter {
                val n = it.name.lowercase()
                n.endsWith(".sh") || n.endsWith("update-binary") || n.endsWith("updater-script")
            }.take(64)
            val installerText = installerEntries.joinToString("\n") { entry ->
                readEntryText(zip, entry, 64 * 1024)
            }.lowercase()
            val isRecoveryInstaller = names.any {
                it.equals("META-INF/com/google/android/update-binary", true) ||
                    it.equals("META-INF/com/google/android/updater-script", true)
            }
            val installerType = when {
                isRecoveryInstaller -> "Recovery-flashable ZIP"
                names.any { it.substringAfterLast('/').equals("module.prop", true) } -> "Magisk module ZIP"
                else -> "Generic ZIP / ADPKG"
            }
            val riskWarnings = linkedSetOf<String>()
            if (isRecoveryInstaller) {
                riskWarnings += "Recovery installer detected. Do not run its update-binary from the Android app."
            }
            if (installerText.contains("mount -o rw,remount") && installerText.contains("/vendor")) {
                riskWarnings += "Installer attempts to remount /vendor read-write."
            }
            if (installerText.contains("/vendor") &&
                (installerText.contains("unzip") || installerText.contains("chmod") || installerText.contains("chcon"))
            ) {
                riskWarnings += "Installer script references direct writes or permission changes under /vendor."
            }
            if (installerText.contains("rm -rf") && installerText.contains("shader")) {
                riskWarnings += "Installer contains recursive shader-cache deletion commands."
            }
            if (installerText.contains("files.so") && names.none { it.substringAfterLast('/').equals("files.so", true) }) {
                riskWarnings += "Installer references files.so, but that file is missing from the archive."
            }
            if (installerText.contains("files.sh") && names.none { it.substringAfterLast('/').equals("files.sh", true) }) {
                riskWarnings += "Installer references files.sh, but that file is missing from the archive."
            }

            val oversizedWithTotal = oversized + if (totalBytes > MAX_TOTAL_BYTES) {
                listOf("TOTAL_UNCOMPRESSED_SIZE_EXCEEDS_LIMIT")
            } else emptyList()

            val lowerNames = names.joinToString(" ").lowercase()
            val gpu = when {
                listOf("freedreno", "turnip", "adreno", "kgsl").any(lowerNames::contains) -> "Adreno / Turnip"
                listOf("panfrost", "panvk", "mali").any(lowerNames::contains) -> "Mali / Panfrost / PanVK"
                listOf("powervr", "img_gpu", "rogue").any(lowerNames::contains) -> "PowerVR candidate"
                "swiftshader" in lowerNames -> "SwiftShader candidate"
                else -> "Unknown / Universal candidate"
            }
            val hasVulkan = entries.any {
                val n = it.name.lowercase()
                n.contains("vulkan") || n.endsWith(".icd") || n.contains("vk_")
            }
            val hasOpenGl = entries.any {
                val n = it.name.lowercase()
                n.contains("libegl") || n.contains("libgles") || n.contains("/egl/") ||
                    n.contains("opengles") || n.contains("angle")
            }
            val api = when {
                hasVulkan && hasOpenGl -> "Vulkan + OpenGL ES / EGL"
                hasVulkan -> "Vulkan"
                hasOpenGl -> "OpenGL ES / EGL"
                else -> "Unknown graphics package"
            }

            val architectures = linkedSetOf<String>()
            names.forEach { name ->
                val lower = name.lowercase()
                when {
                    "arm64-v8a" in lower || "/arm64/" in lower || lower.startsWith("arm64/") -> architectures += "arm64-v8a"
                    "armeabi-v7a" in lower || "/arm/" in lower -> architectures += "armeabi-v7a"
                    "x86_64" in lower -> architectures += "x86_64"
                    "x86" in lower -> architectures += "x86"
                }
            }
            entries.filter { it.name.endsWith(".so", true) && it.size in 20..MAX_ENTRY_BYTES }
                .take(256)
                .forEach { entry ->
                    runCatching {
                        zip.getInputStream(entry).use { input ->
                            val header = ByteArray(20)
                            var offset = 0
                            while (offset < header.size) {
                                val read = input.read(header, offset, header.size - offset)
                                if (read <= 0) break
                                offset += read
                            }
                            if (offset >= 20 && header[0] == 0x7f.toByte() &&
                                header[1] == 'E'.code.toByte() && header[2] == 'L'.code.toByte() &&
                                header[3] == 'F'.code.toByte()
                            ) {
                                val machine = (header[18].toInt() and 0xff) or
                                    ((header[19].toInt() and 0xff) shl 8)
                                when (machine) {
                                    183 -> architectures += "arm64-v8a (ELF)"
                                    40 -> architectures += "armeabi-v7a (ELF)"
                                    62 -> architectures += "x86_64 (ELF)"
                                    3 -> architectures += "x86 (ELF)"
                                }
                            }
                        }
                    }
                }

            val metadata = entries.filter {
                it.name.substringAfterLast('/').equals("meta.json", true) ||
                    it.name.substringAfterLast('/').equals("manifest.json", true)
            }.take(3).mapNotNull { entry ->
                runCatching {
                    val raw = zip.getInputStream(entry).use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(4096)
                        var remaining = MAX_META_BYTES
                        while (remaining > 0) {
                            val count = input.read(buffer, 0, minOf(buffer.size, remaining))
                            if (count <= 0) break
                            out.write(buffer, 0, count)
                            remaining -= count
                        }
                        out.toString(Charsets.UTF_8.name())
                    }
                    val pretty = runCatching { JSONObject(raw).toString(2) }.getOrDefault(raw)
                    entry.name to pretty
                }.getOrNull()
            }

            return DriverBundleReport(
                archiveSha256 = archiveHash,
                fileCount = entries.size,
                totalBytes = totalBytes,
                nativeLibraryCount = entries.count { it.name.endsWith(".so", true) },
                jsonCount = entries.count { it.name.endsWith(".json", true) },
                firmwareCount = entries.count {
                    it.name.contains("firmware", true) || it.name.endsWith(".fw", true) || it.name.endsWith(".bin", true)
                },
                xmlCount = entries.count { it.name.endsWith(".xml", true) },
                scriptCount = entries.count { it.name.endsWith(".sh", true) },
                gpuFamily = gpu,
                graphicsApi = api,
                architectures = architectures,
                unsafePaths = unsafe,
                duplicatePaths = duplicates,
                oversizedEntries = oversizedWithTotal,
                metadataPreview = metadata,
                installerType = installerType,
                riskWarnings = riskWarnings.toList(),
                entries = entries.map { entry ->
                    DriverBundleEntry(
                        path = entry.name,
                        size = entry.size.coerceAtLeast(0L),
                        kind = when {
                            entry.name.endsWith(".so", true) -> "Native library"
                            entry.name.endsWith(".json", true) -> "Metadata"
                            entry.name.endsWith(".xml", true) -> "XML configuration"
                            entry.name.endsWith(".sh", true) -> "Shell script (not executed)"
                            entry.name.contains("firmware", true) || entry.name.endsWith(".fw", true) -> "Firmware"
                            else -> "Asset"
                        }
                    )
                }
            )
        }
    }

    private fun readEntryText(zip: ZipFile, entry: java.util.zip.ZipEntry, maxBytes: Int): String {
        return zip.getInputStream(entry).use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var remaining = maxBytes
            while (remaining > 0) {
                val count = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (count <= 0) break
                out.write(buffer, 0, count)
                remaining -= count
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }
    fun isSafeArchivePath(path: String): Boolean {
        if (path.isBlank() || path.indexOf('\u0000') >= 0 || path.startsWith('/') || path.startsWith('\\')) return false
        if (path.contains('\\')) return false
        if (Regex("^[A-Za-z]:").containsMatchIn(path)) return false
        return path.split('/').none { it == ".." || it == "." || it.isEmpty() }
    }
}
