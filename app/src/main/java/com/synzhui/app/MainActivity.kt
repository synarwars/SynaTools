package com.synzhui.app

import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.widget.*
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.util.zip.ZipFile
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    private val silver = Color.rgb(205, 211, 214)
    private val lime = Color.rgb(174, 239, 91)
    private val dark = Color.rgb(15, 17, 19)
    private val panel = Color.rgb(32, 35, 38)
    private lateinit var body: LinearLayout

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_REQUEST_CODE) {
            val message = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                val uid = runCatching { Shizuku.getUid() }.getOrNull()
                "Shizuku permission granted (UID: " + (uid ?: "unknown") + ")."
            } else {
                "Shizuku permission was not granted."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val SHIZUKU_REQUEST_CODE = 1107
        private const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"
    }
    private val archivePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) inspectArchive(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        showHome()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        super.onDestroy()
    }

    private fun page(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
            setPadding(dp(20), dp(18), dp(20), dp(8))
        }
        val scroll = ScrollView(this)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        val items = listOf("⌂" to "Home", "▣" to "Drivers", "✦" to "XTRAS", "ⓘ" to "About")
        items.forEachIndexed { index, item ->
            val button = TextView(this).apply {
                text = item.first + "\n" + item.second
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(if (index == 0) lime else silver)
                setPadding(dp(4), dp(7), dp(4), dp(7))
                setOnClickListener {
                    when (index) {
                        0 -> showHome()
                        1 -> showDrivers()
                        2 -> showExtras()
                        else -> showAbout()
                    }
                }
            }
            nav.addView(button, LinearLayout.LayoutParams(0, dp(54), 1f))
        }
        root.addView(nav)
        return root
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun brand(subtitle: String) {
        body.addView(TextView(this).apply {
            text = "SYN"
            textSize = 42f
            letterSpacing = -0.02f
            typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC)
            setTextColor(silver)
        })
        body.addView(TextView(this).apply {
            text = "SynZhui"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(silver)
            setPadding(0, dp(2), 0, 0)
        })
        body.addView(TextView(this).apply {
            text = "created by @synarwars"
            textSize = 12f
            letterSpacing = 0.04f
            setTextColor(lime)
            setPadding(0, dp(2), 0, 0)
        })
        if (subtitle.isNotBlank()) {
            body.addView(TextView(this).apply {
                text = subtitle
                textSize = 14f
                setTextColor(silver)
                setPadding(0, dp(18), 0, dp(14))
            })
        } else {
            body.addView(View(this).apply { setBackgroundColor(Color.DKGRAY) },
                LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(14); bottomMargin = dp(16) })
        }
    }
    private fun section(text: String) {
        body.addView(TextView(this).apply {
            this.text = text.uppercase()
            textSize = 11f
            letterSpacing = 0.12f
            setTextColor(lime)
            setPadding(0, dp(16), 0, dp(8))
        })
    }

    private fun tile(title: String, description: String, action: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(18))
            setBackgroundColor(panel)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        box.addView(TextView(this).apply {
            text = title
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(lime)
        })
        box.addView(TextView(this).apply {
            text = description
            textSize = 12f
            setTextColor(silver)
            setPadding(0, dp(7), 0, 0)
        })
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(12)
        body.addView(box, params)
    }

    private fun button(label: String, action: () -> Unit) {
        val view = TextView(this).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(dark)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setBackgroundColor(lime)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(10)
        body.addView(view, params)
    }

    private fun note(message: String) {
        body.addView(TextView(this).apply {
            text = message
            textSize = 12f
            setTextColor(silver)
            setPadding(0, dp(7), 0, dp(9))
        })
    }

    private fun showHome() {
        setContentView(page())
        brand("Android graphics toolkit")
        section("Workspaces")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "Driver Patch" to "Vulkan · OpenGL ES · Universal",
            "XTRAS" to "Device utilities"
        ).forEachIndexed { index, pair ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(18), dp(12), dp(18))
                setBackgroundColor(panel)
                isClickable = true
                isFocusable = true
                setOnClickListener { if (index == 0) showDrivers() else showExtras() }
            }
            card.addView(TextView(this).apply {
                text = pair.first
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(lime)
            })
            card.addView(TextView(this).apply {
                text = pair.second
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(silver)
                setPadding(0, dp(8), 0, 0)
            })
            val params = LinearLayout.LayoutParams(0, dp(138), 1f)
            if (index == 0) params.marginEnd = dp(8) else params.marginStart = dp(8)
            row.addView(card, params)
        }
        body.addView(row)
        section("Support")
        button("Donate via Saweria  ↗") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://saweria.co/synarwars")))
        }
        note("Designed for Android 10 and newer. Driver package compatibility still depends on your device, GPU and vendor implementation.")
    }

    private fun showDrivers() {
        setContentView(page())
        brand("DRIVER PATCH  /  Complete bundle workspace")
        tile("Patch Driver to App", "Search installed apps and drivers, apply Vulkan APK patching, or open per-app OpenGL ES controls.") {
            startActivity(Intent(this, AppPatchActivity::class.java))
        }
        tile("Online driver catalog", "Browse community driver releases and import ZIP / ADPKG packages into the private library.") {
            startActivity(Intent(this, DriverCatalogActivity::class.java))
        }
        tile("Vulkan Driver", "Inspect Vulkan libraries, metadata and supporting files.") { chooseArchive() }
        tile("OpenGL ES / ANGLE per-app", "Select a target app and request Android ANGLE OpenGL ES rendering where supported.") {
            startActivity(Intent(this, GamingToolsActivity::class.java))
        }
        tile("OpenGL ES Driver package", "Inspect EGL, GLES, HAL, firmware and companion assets.") { chooseArchive() }
        tile("Universal Driver package", "Inspect Adreno and non-Adreno driver layouts; unsupported GPU injection is not attempted.") { chooseArchive() }
        button("Select driver bundle  (.zip / .adpkg)") { chooseArchive() }
        note("Adreno Vulkan APK patching uses the embedded libadrenotools bootstrap. OpenGL ES selection uses Android ANGLE settings where available. Mali/PanVK and other arm64 Vulkan HAL bundles may be injected through the custom loader only when compatible with the device; this path has not yet been validated on every GPU. OpenGL ES packages are inspected, while ANGLE selection uses Android settings.")
    }

    private fun chooseArchive() {
        archivePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
    }

    private fun inspectArchive(uri: Uri) {
        setContentView(page())
        brand("DRIVER PATCH  /  Analyzing bundle")
        note("Reading archive safely. Large packages are processed in the background.")
        Thread {
            val result = runCatching {
                val file = File(cacheDir, "synzhui_driver_bundle.zip")
                val input = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Android could not open the selected file.")
                input.use { source -> file.outputStream().use { sink ->
                    val buffer = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 512L * 1024L * 1024L) { "Driver archive exceeds 512 MB" }
                        sink.write(buffer, 0, count)
                    }
                } }
                DriverBundleAnalyzer.analyze(file)
            }
            runOnUiThread {
                setContentView(page())
                if (result.isSuccess) {
                    brand("DRIVER PATCH  /  Bundle analysis")
                    renderBundleReport(result.getOrThrow())
                } else {
                    brand("DRIVER PATCH  /  Read error")
                    note(result.exceptionOrNull()?.message ?: "The selected archive could not be read.")
                }
                button("Select another bundle") { chooseArchive() }
                button("Back to Driver Patch") { showDrivers() }
            }
        }.start()
    }

    private fun renderBundleReport(report: DriverBundleReport) {
        section("Package summary")
        note(
            "Files: ${report.fileCount}\n" +
            "Uncompressed size: ${report.totalBytes / 1048576} MB\n" +
            "Native libraries (.so): ${report.nativeLibraryCount}\n" +
            "JSON metadata: ${report.jsonCount}\n" +
            "Firmware / binary assets: ${report.firmwareCount}\n" +
            "XML configuration: ${report.xmlCount}\n" +
            "Shell scripts (not executed): ${report.scriptCount}"
        )
        note("SHA-256: ${report.archiveSha256}")
        note("Installer type: ${report.installerType}")
        if (report.riskWarnings.isNotEmpty()) {
            section("Installer safety warnings")
            report.riskWarnings.forEach { warning -> note("⚠ $warning") }
        }
        note("GPU family: ${report.gpuFamily}\nGraphics API: ${report.graphicsApi}\nArchitectures: ${report.architectures.joinToString().ifBlank { "Not identified" }}")
        if (report.unsafePaths.isNotEmpty()) note("Security warning: ${report.unsafePaths.size} unsafe archive path(s). Do not extract or install this package.")
        if (report.duplicatePaths.isNotEmpty()) note("Warning: ${report.duplicatePaths.size} duplicate file path(s) detected.")
        if (report.oversizedEntries.isNotEmpty()) note("Safety limit exceeded: ${report.oversizedEntries.joinToString().take(1200)}")
        note(if (report.isStructurallyValid) {
            "Archive structure passed basic path, duplicate and size checks. GPU/device compatibility and signature integrity still require separate validation."
        } else {
            "Archive is not safe to stage. No files were extracted or installed."
        })
        section("Metadata")
        if (report.metadataPreview.isEmpty()) note("No readable meta.json or manifest.json file found.")
        else report.metadataPreview.forEach { (path, preview) -> note(path + "\n" + preview) }
        section("Complete file inventory")
        report.entries.forEach { entry ->
            val size = if (entry.size > 0) "  ·  ${entry.size / 1024} KB" else ""
            note("${entry.path}  ·  ${entry.kind}$size")
        }
    }

    @Suppress("DEPRECATION")
    private fun showDisplayDiagnostics() {
        val metrics = android.util.DisplayMetrics()
        windowManager.defaultDisplay.getRealMetrics(metrics)
        val refreshRate = windowManager.defaultDisplay.refreshRate
        note("Resolution: ${metrics.widthPixels} × ${metrics.heightPixels}\nDensity: ${metrics.densityDpi} dpi\nRefresh rate: ${"%.2f".format(refreshRate)} Hz")
    }

    private fun showBatteryThermalStatus() {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra("level", -1) ?: -1
        val temperature = battery?.getIntExtra("temperature", -1) ?: -1
        val status = battery?.getIntExtra("status", -1) ?: -1
        val charging = when (status) {
            2 -> "Charging"
            5 -> "Full"
            3, 4 -> "Not charging"
            else -> "Unknown"
        }
        val power = getSystemService(POWER_SERVICE) as PowerManager
        val thermal = when (power.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "None"
            PowerManager.THERMAL_STATUS_LIGHT -> "Light"
            PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
            PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
            else -> "Unknown"
        }
        note("Battery: ${if (level >= 0) "$level%" else "Unavailable"}\nBattery temperature: ${if (temperature >= 0) "${temperature / 10.0} °C" else "Unavailable"}\nCharging: $charging\nThermal status: $thermal")
    }
    private fun showExtras() {
        setContentView(page())
        brand("XTRAS  /  Device utilities")
        tile("Gaming workspace", "Game library, app optimization, display tuning, overlays, DNS, configuration editor, logs and automation.") {
            startActivity(Intent(this, GamingToolsActivity::class.java))
        }
        tile("Root / Shizuku access", "Check available privilege without changing system files.") {
            checkPrivilegeAccess()
        }
        button("Shizuku setup guide  ↗") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_DOWNLOAD_URL)))
        }
        tile("Graphics hardware profile", "Read GPU and graphics system properties for compatibility checks.") {
            showGraphicsHardwareProfile()
        }
        tile("System overview", "Android version, SDK, device and hardware model.") {
            note("Android: ${android.os.Build.VERSION.RELEASE}\nSDK: ${android.os.Build.VERSION.SDK_INT}\nDevice: ${android.os.Build.DEVICE}\nModel: ${android.os.Build.MODEL}\nManufacturer: ${android.os.Build.MANUFACTURER}\nSupported ABIs: ${android.os.Build.SUPPORTED_ABIS.joinToString()}")
        }
        tile("Memory status", "View current runtime memory availability.") {
            val info = android.app.ActivityManager.MemoryInfo()
            (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(info)
            note("Available memory: ${info.availMem / 1048576} MB\nTotal memory: ${info.totalMem / 1048576} MB\nLow memory: ${info.lowMemory}")
        }
        tile("Display diagnostics", "Read screen resolution, density and refresh rate.") {
            showDisplayDiagnostics()
        }
        tile("Battery & thermal status", "Read battery level, temperature and Android thermal status.") {
            showBatteryThermalStatus()
        }
        tile("Storage settings", "Open Android storage management.") {
            runCatching { startActivity(Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                .onFailure { note("Storage settings are unavailable on this device.") }
        }
        tile("Clear SynZhui temporary cache", "Delete temporary files created by this app only.") {
            val bytes = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            note("Cleared app temporary cache: ${bytes / 1024} KB")
        }
        note("Android restricts ordinary apps from clearing other apps' private cache or forcing system-wide RAM cleanup. This action only clears SynZhui's own temporary cache.")
    }

    private fun checkPrivilegeAccess() {
        val shizukuStatus = runCatching {
            when {
                !Shizuku.pingBinder() -> "Shizuku: service not connected. Start Shizuku first."
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> {
                    if (Shizuku.shouldShowRequestPermissionRationale()) {
                        "Shizuku: permission previously denied. Review permission in Shizuku."
                    } else {
                        Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
                        "Shizuku: permission request sent."
                    }
                }
                else -> "Shizuku: permission granted (UID " + Shizuku.getUid() + "; 0=root, 2000=ADB shell)."
            }
        }.getOrElse { "Shizuku: unavailable (" + (it.message ?: "unknown error") + ")." }

        Thread {
            val rootStatus = runCatching {
                val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
                val finished = process.waitFor(8, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroy()
                    "Root: check timed out."
                } else {
                    val output = process.inputStream.bufferedReader().use { it.readText() }
                    if (process.exitValue() == 0 && output.contains("uid=0")) "Root: available."
                    else "Root: not granted or unavailable."
                }
            }.getOrElse { "Root: unavailable." }
            runOnUiThread {
                note(rootStatus + "\n" + shizukuStatus + "\nNo driver files are changed by this diagnostic.")
            }
        }.start()
    }
    private fun showGraphicsHardwareProfile() {
        Thread {
            val keys = listOf("ro.hardware", "ro.hardware.egl", "ro.hardware.vulkan", "ro.board.platform", "ro.soc.manufacturer", "ro.soc.model")
            val properties = keys.associateWith { key ->
                runCatching {
                    val process = Runtime.getRuntime().exec(arrayOf("getprop", key))
                    if (!process.waitFor(2, TimeUnit.SECONDS)) {
                        process.destroy()
                        ""
                    } else process.inputStream.bufferedReader().use { it.readText().trim() }
                }.getOrDefault("")
            }
            val sysfsGpu = listOf("/sys/class/kgsl/kgsl-3d0/gpu_model", "/sys/class/misc/mali0/device/gpuinfo")
                .firstNotNullOfOrNull { path -> runCatching { File(path).takeIf { it.canRead() }?.readText()?.trim() }.getOrNull()?.takeIf { it.isNotBlank() } }
            val evidence = (properties.values + listOf(sysfsGpu.orEmpty(), android.os.Build.HARDWARE, android.os.Build.BOARD)).joinToString(" ").lowercase()
            val gpu = when {
                listOf("adreno", "qcom", "qualcomm", "kgsl").any(evidence::contains) -> "Qualcomm / Adreno candidate"
                listOf("mali", "panfrost", "panvk", "exynos").any(evidence::contains) -> "ARM Mali candidate"
                listOf("powervr", "rogue").any(evidence::contains) -> "PowerVR candidate"
                listOf("xclipse", "samsung") .any(evidence::contains) -> "Samsung Xclipse candidate"
                else -> "Unknown GPU family"
            }
            val soc = if (android.os.Build.VERSION.SDK_INT >= 31) android.os.Build.SOC_MODEL else "Not exposed by this Android version"
            val summary = buildString {
                append("GPU family: ").append(gpu).append("\\n")
                append("GPU model evidence: ").append(sysfsGpu ?: "Not readable").append("\\n")
                append("SoC: ").append(soc).append("\\n")
                append("Hardware: ").append(android.os.Build.HARDWARE).append("\\n")
                append("Board: ").append(android.os.Build.BOARD).append("\\n")
                append("ABIs: ").append(android.os.Build.SUPPORTED_ABIS.joinToString()).append("\\n")
                properties.forEach { (key, value) -> if (value.isNotBlank()) append(key).append(": ").append(value).append("\\n") }
                append("This is a compatibility hint, not a guarantee that a driver can be installed.")
            }
            runOnUiThread { note(summary) }
        }.start()
    }
    private fun showAbout() {
        setContentView(page())
        brand("ABOUT SYNZHUI")
        note("SynZhui\ncreated by @synarwars\nLauncher label: SYNZ\nMinimum Android: 10 (API 29)\nInterface: Silver / Black / Light Green")
        button("Donate via Saweria  ↗") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://saweria.co/synarwars")))
        }
    }
}
