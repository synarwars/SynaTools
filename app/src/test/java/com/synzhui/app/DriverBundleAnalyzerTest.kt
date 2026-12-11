package com.synzhui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DriverBundleAnalyzerTest {
    @Test
    fun rejectsUnsafeArchivePaths() {
        assertFalse(DriverBundleAnalyzer.isSafeArchivePath("../escape.so"))
        assertFalse(DriverBundleAnalyzer.isSafeArchivePath("/absolute/file.so"))
        assertFalse(DriverBundleAnalyzer.isSafeArchivePath("C:/windows/file.so"))
        assertFalse(DriverBundleAnalyzer.isSafeArchivePath("folder\\..\\escape.so"))
        assertTrue(DriverBundleAnalyzer.isSafeArchivePath("lib/arm64-v8a/libvulkan.so"))
    }

    @Test
    fun duplicatePathsMakeReportUnsafeToStage() {
        val report = DriverBundleReport(
            archiveSha256 = "0".repeat(64),
            fileCount = 2,
            totalBytes = 10,
            nativeLibraryCount = 0,
            jsonCount = 0,
            firmwareCount = 0,
            xmlCount = 0,
            scriptCount = 0,
            gpuFamily = "Unknown",
            graphicsApi = "Unknown",
            architectures = emptySet(),
            unsafePaths = emptyList(),
            duplicatePaths = listOf("same/file.so"),
            oversizedEntries = emptyList(),
            metadataPreview = emptyList(),
            entries = emptyList()
        )
        assertFalse(report.isSafeToStage)
    }

    @Test
    fun detectsTurnipVulkanBundleAndElfArchitecture() {
        val file = File.createTempFile("synzhui-driver-test", ".zip")
        try {
            ZipOutputStream(file.outputStream()).use { zip ->
                val elf = ByteArray(20)
                elf[0] = 0x7f
                elf[1] = 'E'.code.toByte()
                elf[2] = 'L'.code.toByte()
                elf[3] = 'F'.code.toByte()
                elf[18] = 183.toByte()
                zip.putNextEntry(ZipEntry("lib/arm64-v8a/libvulkan_freedreno.so"))
                zip.write(elf)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("meta.json"))
                zip.write("{\"name\":\"Turnip test\"}".toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("lib/arm64-v8a/libEGL_angle.so"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }

            val report = DriverBundleAnalyzer.analyze(file)
            assertEquals(64, report.archiveSha256.length)
            assertEquals("Adreno / Turnip", report.gpuFamily)
            assertEquals("Vulkan + OpenGL ES / EGL", report.graphicsApi)
            assertTrue(report.architectures.contains("arm64-v8a (ELF)"))
            assertTrue(report.isSafeToStage)
            assertEquals(3, report.fileCount)
            assertEquals(1, report.metadataPreview.size)
        } finally {
            file.delete()
        }
    }
}
