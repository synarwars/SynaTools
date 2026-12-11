package com.synzhui.bootstrap;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.app.Application;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.util.Log;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

public final class SynZhuiAppComponentFactory extends AppComponentFactory {
    private static final String TAG = "SynZhuiBootstrap";
    private static final String ORIGINAL_FACTORY_KEY = "com.synzhui.ORIGINAL_FACTORY";
    private static volatile boolean initialized = false;
    private static AppComponentFactory originalFactory = null;

    private static native boolean nativeInit(String hookLibDir, String driverDir, String driverName);
    private static native void nativeSetTurbo(boolean enabled);

    private static synchronized void initialize(ApplicationInfo info) {
        if (initialized) return;
        initialized = true;
        try {
            if (info == null || info.dataDir == null || info.sourceDir == null) return;
            resolveOriginalFactory(info);
            File nativeDirectory = new File(info.dataDir, "files/synzhui/native");
            extractEmbeddedNativeLibraries(info.sourceDir, nativeDirectory);
            String nativeDir = nativeDirectory.getAbsolutePath();
            File bridge = new File(nativeDirectory, "libsynzhui_bridge.so");
            if (!bridge.isFile()) {
                Log.w(TAG, "Native bridge missing; using stock graphics driver");
                return;
            }
            System.load(bridge.getAbsolutePath());
            File driverRoot = new File(info.dataDir, "files/synzhui/drivers/current");
            extractEmbeddedDriver(info.sourceDir, driverRoot);
            File meta = findMeta(driverRoot);
            String libraryName = meta == null ? null : new JSONObject(readFile(meta)).optString("libraryName", null);
            if (libraryName == null || libraryName.trim().isEmpty() || "null".equals(libraryName)) {
                libraryName = findVulkanLibrary(driverRoot);
            }
            if (libraryName == null) {
                Log.w(TAG, "No Vulkan library in embedded driver bundle");
                return;
            }
            File library = new File(driverRoot, libraryName);
            if (!library.isFile()) {
                library = findByBasename(driverRoot, new File(libraryName).getName());
            }
            if (library == null || !library.isFile()) {
                Log.w(TAG, "Driver library not found: " + libraryName);
                return;
            }
            String parent = library.getParentFile().getAbsolutePath() + File.separator;
            boolean ok = nativeInit(nativeDir, parent, library.getName());
            Log.i(TAG, "Custom Vulkan initialization: " + ok + " (" + library.getName() + ")");
            if (ok && hasAsset(info.sourceDir, "assets/synzhui_turbo.flag")) {
                nativeSetTurbo(true);
                Log.i(TAG, "Adreno turbo mode enabled by APK profile");
            }
        } catch (Throwable t) {
            Log.e(TAG, "Driver bootstrap failed; application will continue with system graphics", t);
        }
    }

    private static void resolveOriginalFactory(ApplicationInfo info) {
        try {
            String name = readOriginalFactoryFromApk(info.sourceDir);
            if ((name == null || name.trim().isEmpty()) && info.metaData != null) {
                name = info.metaData.getString(ORIGINAL_FACTORY_KEY);
            }
            if (name == null || name.trim().isEmpty()) return;
            if (name.startsWith(".")) name = info.packageName + name;
            else if (!name.contains(".")) name = info.packageName + "." + name;
            Class<?> type = Class.forName(name, true, SynZhuiAppComponentFactory.class.getClassLoader());
            originalFactory = (AppComponentFactory) type.getDeclaredConstructor().newInstance();
        } catch (Throwable t) {
            Log.e(TAG, "Could not create original AppComponentFactory", t);
        }
    }

    private static void extractEmbeddedNativeLibraries(String apkPath, File destination) throws Exception {
        File marker = new File(destination, ".ready");
        String expectedHash = readAssetText(apkPath, "assets/synzhui_native.sha256");
        if (expectedHash != null && marker.isFile() && expectedHash.equals(readTextFile(marker)) &&
            new File(destination, "libsynzhui_bridge.so").isFile()) return;
        deleteTree(destination);
        destination.mkdirs();
        long total = 0;
        try (ZipFile apk = new ZipFile(apkPath)) {
            java.util.Enumeration<? extends ZipEntry> entries = apk.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String path = entry.getName();
                String prefix = "assets/synzhui_native/";
                if (!path.startsWith(prefix) || entry.isDirectory()) continue;
                String relative = path.substring(prefix.length());
                if (!safePath(relative)) throw new IllegalStateException("Unsafe embedded native path");
                File target = new File(destination, relative);
                if (!target.getCanonicalPath().startsWith(destination.getCanonicalPath() + File.separator)) {
                    throw new IllegalStateException("Native library path escaped destination");
                }
                try (InputStream in = apk.getInputStream(entry); FileOutputStream out = new FileOutputStream(target)) {
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = in.read(buffer)) != -1) {
                        total += count;
                        if (total > 96L * 1024L * 1024L) throw new IllegalStateException("Embedded native libraries exceed limit");
                        out.write(buffer, 0, count);
                    }
                }
                target.setReadable(true, true);
                target.setExecutable(true, true);
            }
        }
        if (!new File(destination, "libsynzhui_bridge.so").isFile()) {
            throw new IllegalStateException("Embedded native bridge is missing");
        }
        writeTextFile(marker, expectedHash == null ? "" : expectedHash);
    }

    private static String readAssetText(String apkPath, String assetName) {
        try (ZipFile apk = new ZipFile(apkPath)) {
            ZipEntry entry = apk.getEntry(assetName);
            if (entry == null) return null;
            try (InputStream in = apk.getInputStream(entry)) {
                byte[] data = new byte[4096];
                int count = in.read(data);
                return count <= 0 ? null : new String(data, 0, count, java.nio.charset.StandardCharsets.UTF_8).trim();
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not read embedded asset " + assetName, t);
            return null;
        }
    }

    private static String readTextFile(File file) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            byte[] data = new byte[4096];
            int count = in.read(data);
            return count <= 0 ? "" : new String(data, 0, count, java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (Throwable ignored) { return ""; }
    }

    private static void writeTextFile(File file, String value) throws Exception {
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static boolean hasAsset(String apkPath, String name) {
        try (ZipFile apk = new ZipFile(apkPath)) {
            return apk.getEntry(name) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String readOriginalFactoryFromApk(String apkPath) {
        try (ZipFile apk = new ZipFile(apkPath)) {
            ZipEntry entry = apk.getEntry("assets/synzhui_original_factory.txt");
            if (entry == null) return null;
            try (InputStream in = apk.getInputStream(entry)) {
                byte[] data = new byte[4096];
                int count = in.read(data);
                if (count <= 0) return null;
                String value = new String(data, 0, count, java.nio.charset.StandardCharsets.UTF_8).trim();
                return value.isEmpty() ? null : value;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not read original factory asset", t);
            return null;
        }
    }

    private static void extractEmbeddedDriver(String apkPath, File destination) throws Exception {
        String expectedHash = readAssetText(apkPath, "assets/synzhui_driver.sha256");
        File marker = new File(destination, ".ready");
        if (expectedHash != null && marker.isFile() && expectedHash.equals(readTextFile(marker))) return;
        File parent = destination.getParentFile();
        if (parent != null) parent.mkdirs();
        File staging = new File(parent, "current.extracting");
        deleteTree(staging);
        staging.mkdirs();
        try (ZipFile apk = new ZipFile(apkPath)) {
            ZipEntry embedded = apk.getEntry("assets/synzhui_driver.zip");
            if (embedded == null) throw new IllegalStateException("Embedded driver package is missing");
            File temp = new File(parent, "driver_payload.zip");
            try (InputStream in = apk.getInputStream(embedded); FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[65536];
                long total = 0;
                int count;
                while ((count = in.read(buffer)) != -1) {
                    total += count;
                    if (total > 512L * 1024L * 1024L) throw new IllegalStateException("Driver archive exceeds limit");
                    out.write(buffer, 0, count);
                }
            }
            int entries = 0;
            long expanded = 0;
            try (ZipInputStream zip = new ZipInputStream(new java.io.FileInputStream(temp))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    if (++entries > 20000) throw new IllegalStateException("Too many driver files");
                    String name = entry.getName();
                    if (!safePath(name)) throw new IllegalStateException("Unsafe driver archive path");
                    File target = new File(staging, name);
                    String base = staging.getCanonicalPath() + File.separator;
                    if (!target.getCanonicalPath().startsWith(base)) throw new IllegalStateException("Driver path escaped staging directory");
                    if (entry.isDirectory()) {
                        target.mkdirs();
                    } else {
                        File p = target.getParentFile();
                        if (p != null) p.mkdirs();
                        try (FileOutputStream out = new FileOutputStream(target)) {
                            byte[] buffer = new byte[65536];
                            int count;
                            while ((count = zip.read(buffer)) != -1) {
                                expanded += count;
                                if (expanded > 1024L * 1024L * 1024L) throw new IllegalStateException("Expanded driver exceeds limit");
                                out.write(buffer, 0, count);
                            }
                        }
                        target.setReadable(true, true);
                        if (name.endsWith(".so")) target.setExecutable(true, true);
                    }
                    zip.closeEntry();
                }
            } finally {
                temp.delete();
            }
        }
        writeTextFile(new File(staging, ".ready"), expectedHash == null ? "" : expectedHash);
        deleteTree(destination);
        if (!staging.renameTo(destination)) throw new IllegalStateException("Could not finalize driver bundle");
    }

    private static boolean safePath(String path) {
        if (path == null || path.length() == 0 || path.startsWith("/") || path.indexOf(92) >= 0 || path.indexOf(0) >= 0) return false;
        String normalized = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        if (normalized.length() == 0) return false;
        String[] parts = normalized.split("/");
        for (String part : parts) if (part.length() == 0 || ".".equals(part) || "..".equals(part)) return false;
        return true;
    }

    private static File findMeta(File root) {
        File[] files = root.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && "meta.json".equalsIgnoreCase(f.getName())) return f;
            if (f.isDirectory()) {
                File found = findMeta(f);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static File findByBasename(File root, String name) {
        File[] files = root.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && name.equals(f.getName())) return f;
            if (f.isDirectory()) {
                File found = findByBasename(f, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String findVulkanLibrary(File root) {
        File[] files = root.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".so") &&
                (f.getName().toLowerCase().contains("vulkan") || f.getName().toLowerCase().contains("freedreno"))) return f.getName();
            if (f.isDirectory()) {
                String found = findVulkanLibrary(f);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static String readFile(File file) throws Exception {
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            byte[] b = new byte[(int)Math.min(file.length(), 131072)];
            int n = in.read(b);
            return new String(b, 0, Math.max(0, n), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }

    @Override public ClassLoader instantiateClassLoader(ClassLoader cl, ApplicationInfo info) {
        initialize(info);
        return originalFactory != null ? originalFactory.instantiateClassLoader(cl, info) : super.instantiateClassLoader(cl, info);
    }
    @Override public Application instantiateApplication(ClassLoader cl, String name) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return originalFactory != null ? originalFactory.instantiateApplication(cl, name) : super.instantiateApplication(cl, name);
    }
    @Override public Activity instantiateActivity(ClassLoader cl, String name, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return originalFactory != null ? originalFactory.instantiateActivity(cl, name, intent) : super.instantiateActivity(cl, name, intent);
    }
    @Override public Service instantiateService(ClassLoader cl, String name, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return originalFactory != null ? originalFactory.instantiateService(cl, name, intent) : super.instantiateService(cl, name, intent);
    }
    @Override public BroadcastReceiver instantiateReceiver(ClassLoader cl, String name, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return originalFactory != null ? originalFactory.instantiateReceiver(cl, name, intent) : super.instantiateReceiver(cl, name, intent);
    }
    @Override public ContentProvider instantiateProvider(ClassLoader cl, String name) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return originalFactory != null ? originalFactory.instantiateProvider(cl, name) : super.instantiateProvider(cl, name);
    }
}
