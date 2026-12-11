package com.synzhui.app

import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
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

    private val archivePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) inspectArchive(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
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
            textSize = 39f
            letterSpacing = 0.08f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
            setTextColor(silver)
        })
        body.addView(TextView(this).apply {
            text = "SynZhui  /  created by @synarwars"
            textSize = 12f
            letterSpacing = 0.04f
            setTextColor(lime)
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
        tile("Vulkan Driver", "Inspect Vulkan libraries, metadata and supporting files.") { chooseArchive() }
        tile("OpenGL ES Driver", "Inspect EGL, GLES, HAL, firmware and companion assets.") { chooseArchive() }
        tile("Universal Driver", "Inspect Adreno and non-Adreno driver package layouts.") { chooseArchive() }
        button("Select driver bundle  (.zip / .adpkg)") { chooseArchive() }
        note("The current build analyzes and stages package information only. It does not install or replace active system graphics drivers.")
    }

    private fun chooseArchive() {
        archivePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
    }

    private fun inspectArchive(uri: Uri) {
        val file = File(cacheDir, "synzhui_driver_bundle.zip")
        try {
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Android could not open the selected file.")
            input.use { source -> file.outputStream().use { sink -> source.copyTo(sink) } }
            setContentView(page())
            brand("DRIVER PATCH  /  Bundle analysis")
            ZipFile(file).use { zip ->
                val entries = zip.entries().toList().filterNot { it.isDirectory }
                val names = entries.map { it.name }
                val libraries = entries.filter { it.name.endsWith(".so", true) }
                val jsonFiles = entries.filter { it.name.endsWith(".json", true) }
                val firmware = entries.filter { it.name.contains("firmware", true) || it.name.endsWith(".fw", true) }
                val xmlFiles = entries.filter { it.name.endsWith(".xml", true) }
                val scripts = entries.filter { it.name.endsWith(".sh", true) }
                val unsafe = names.filter { it.startsWith("/") || it.split("/").contains("..") }
                val duplicates = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
                val lowerNames = names.joinToString(" ").lowercase()
                val gpu = when {
                    "freedreno" in lowerNames || "turnip" in lowerNames || "adreno" in lowerNames -> "Adreno / Turnip"
                    "panfrost" in lowerNames || "panvk" in lowerNames || "mali" in lowerNames -> "Mali / Panfrost / PanVK"
                    "img" in lowerNames || "powervr" in lowerNames -> "PowerVR candidate"
                    "swiftshader" in lowerNames -> "SwiftShader candidate"
                    else -> "Unknown / Universal candidate"
                }
                val graphics = when {
                    entries.any { it.name.contains("libvulkan", true) || it.name.contains("vulkan.", true) } -> "Vulkan package detected"
                    entries.any { it.name.contains("libEGL", true) || it.name.contains("libGLES", true) || it.name.contains("/egl/", true) } -> "OpenGL ES / EGL package detected"
                    else -> "Graphics package type not identified"
                }

                section("Package summary")
                note("Files: ${entries.size}\nNative libraries (.so): ${libraries.size}\nJSON metadata: ${jsonFiles.size}\nFirmware assets: ${firmware.size}\nXML configuration: ${xmlFiles.size}\nShell scripts: ${scripts.size}")
                note("GPU family: $gpu\nPackage type: $graphics")
                if (unsafe.isNotEmpty()) note("Warning: ${unsafe.size} unsafe archive path(s) detected. Do not extract this bundle.")
                if (duplicates.isNotEmpty()) note("Warning: ${duplicates.size} duplicate file path(s) detected.")
                section("Metadata")
                val metaEntries = jsonFiles.filter { it.name.substringAfterLast('/').equals("meta.json", true) }
                if (metaEntries.isEmpty()) {
                    note("No meta.json file found in this archive.")
                } else {
                    metaEntries.take(3).forEach { entry ->
                        val raw = zip.getInputStream(entry).bufferedReader().use { it.readText().take(12000) }
                        val pretty = runCatching { JSONObject(raw).toString(2) }.getOrDefault(raw)
                        note(entry.name + "\n" + pretty)
                    }
                }
                section("Complete file inventory")
                entries.forEach { entry ->
                    val size = if (entry.size >= 0) "  ·  ${entry.size / 1024} KB" else ""
                    note(entry.name + size)
                }
            }
        } catch (error: Exception) {
            setContentView(page())
            brand("DRIVER PATCH  /  Read error")
            note(error.message ?: "The selected archive could not be read.")
        }
        button("Select another bundle") { chooseArchive() }
        button("Back to Driver Patch") { showDrivers() }
    }

    private fun showExtras() {
        setContentView(page())
        brand("XTRAS  /  Device utilities")
        tile("System overview", "Android version, SDK, device and hardware model.") {
            note("Android: ${android.os.Build.VERSION.RELEASE}\nSDK: ${android.os.Build.VERSION.SDK_INT}\nDevice: ${android.os.Build.DEVICE}\nModel: ${android.os.Build.MODEL}\nManufacturer: ${android.os.Build.MANUFACTURER}\nSupported ABIs: ${android.os.Build.SUPPORTED_ABIS.joinToString()}")
        }
        tile("Memory status", "View current runtime memory availability.") {
            val info = android.app.ActivityManager.MemoryInfo()
            (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(info)
            note("Available memory: ${info.availMem / 1048576} MB\nTotal memory: ${info.totalMem / 1048576} MB\nLow memory: ${info.lowMemory}")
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

    private fun showAbout() {
        setContentView(page())
        brand("ABOUT SYNZHUI")
        note("SynZhui\ncreated by @synarwars\nLauncher label: SYNZ\nMinimum Android: 10 (API 29)\nInterface: Silver / Black / Light Green")
        button("Donate via Saweria  ↗") {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://saweria.co/synarwars")))
        }
    }
}
