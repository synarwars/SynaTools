# SynZhui
**Android graphics toolkit — created by @synarwars**

SynZhui is a standalone Android application for graphics-driver workflows and device utilities. The application has two separate workspaces: **Driver Patch** and **XTRAS**.

## Identity and interface
- Application name: **SynZhui**
- Launcher name: **SYNZ**
- Wordmark: connected SYN lettering in silver with a light-green accent
- Interface palette: black, silver, and light green
- Home screen: two horizontal square workspaces — Driver Patch and XTRAS
- Bottom navigation: icon-only controls
- Support: [Donate via Saweria](https://saweria.co/synarwars)

## Driver Patch
Driver Patch is the dedicated graphics-driver workspace. It keeps the Vulkan and OpenGL ES workflows separate and includes a Universal entry for non-Adreno driver packages. Driver bundles are treated as complete packages: native libraries, JSON metadata, manifests, firmware, XML, scripts, and companion assets are inventoried together rather than treating one `.so` file as the whole driver.

The workflow includes installed-app selection, manual APK selection, driver catalog browsing, local driver import, package inspection, Vulkan patch options, OpenGL ES package handling, and stock restoration controls. Actual driver deployment depends on the selected method, device GPU, Android vendor implementation, ABI, and available Root/Shizuku privileges.

## XTRAS
XTRAS is the separate device-utilities workspace. It contains the device/game tools, diagnostics, overlays, display controls, audio controls, network settings, automation, app management, and other utility screens implemented in the standalone SynZhui project.

## Compatibility
- Minimum Android version: Android 10 (API 29)
- Compile SDK: Android 35
- Language: Kotlin
- Build: Gradle / Android Gradle Plugin
- Supported native ABI for the current Vulkan APK bootstrap: arm64-v8a

## Build APK
1. Open the repository's **Actions** tab.
2. Select **SynZhui Android APK**.
3. Run the workflow or wait for the workflow triggered by a push to `main`.
4. When the build succeeds, download the **SynZhui-debug** artifact.

The debug artifact is intended for testing. It is not a production release signature.

## Reference policy
The supplied Ka0SGFX and Catsmoker archives are used as feature and workflow references only. This repository is maintained as a separate SynZhui implementation; source archive artwork, keystores, README files, and unrelated bundled material are not used as SynZhui application assets.
