<!-- SynZhui · Standalone Android graphics and gaming toolkit -->

<div align="center">

# SYNZHUI

### Graphics Driver Patching · Gaming Tools · System Utilities

**A standalone Android toolkit with two independent workspaces.**

[![Android Build](https://github.com/synarwars/SynaTools/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/synarwars/SynaTools/actions/workflows/android.yml)
[![Android](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Architectures](https://img.shields.io/badge/Build-ARM64%20%7C%20Universal-64748b)](#download--install)
[![Licenses](https://img.shields.io/badge/Licenses-Upstream%20terms-informational)](#licenses--credits)

**Launcher:** `SYNZ` · **App:** `SynZhui` · **Created by:** `@synarwars`

[⬇ Download latest build](https://github.com/synarwars/SynaTools/actions/workflows/android.yml) · [Report a bug](https://github.com/synarwars/SynaTools/issues) · [Donate](https://saweria.co/synarwars)

</div>

---

## ✦ About SynZhui

SynZhui combines a graphics-driver patching workflow with a broad gaming and system toolkit, while keeping their interfaces and responsibilities separate.

| Workspace | What it does |
|---|---|
| **Driver Patch** | Graphics driver catalog, APK patch/injection workflows, manual search, and supported Root or Shizuku operations. |
| **XTRAS** | Gaming and system utilities derived from the C reference project, retaining its feature screens and layout. |

## ◈ Driver Patch

A dedicated workspace for managing supported graphics-driver packages and applying them to compatible Android apps.

### Graphics paths

- **Vulkan** — select a compatible driver package and use the APK patching workflow.
- **OpenGL ES / ANGLE** — use the available ANGLE route to translate OpenGL ES rendering through the selected Vulkan driver. This does **not** replace the phone's native vendor GLES libraries.
- **Universal** — removes the Adreno-only catalog restriction for supported non-Adreno Vulkan driver packages. Actual compatibility still depends on the GPU, Android version, driver and target app.

### Driver and app management

- Driver catalog with manual search.
- Installed-app list, manual app search and app picker.
- Full driver ZIP bundle handling, including libraries and accompanying metadata/configuration files where supplied.
- APK patching and injection workflow.
- Root Zero-Patch and Shizuku operation paths, subject to device support and authorization.
- Restore workflow for supported changes.

> **Compatibility:** Universal mode broadens the driver selection path; it does not make incompatible drivers interchangeable or guarantee support for every GPU.

## ◈ XTRAS

XTRAS is the separate gaming and system-tool workspace based on the C reference source. Its original feature screens and layout are retained as a distinct area of SynZhui.

The tools available can depend on the device, Android release, permissions and integrated source modules. Open XTRAS in the app to see the functions available in your build.

## ⬇ Download & install

1. Open **[GitHub Actions](https://github.com/synarwars/SynaTools/actions/workflows/android.yml)**.
2. Select the latest successful **SynZhui Android Build** run.
3. Find the **Artifacts** section and download **SynZhui-debug**.
4. Extract the artifact if it is downloaded as a ZIP.
5. Install the APK variant that matches your device.

### Which APK should I choose?

| Variant | Recommended use |
|---|---|
| **ARM64-v8a** | Preferred for modern 64-bit Android phones, including POCO F1. |
| **Universal** | A broadly packaged option when you need compatibility across supported ABIs. |

Install one variant at a time. If Android reports a signature conflict, an older build signed with a different key may need to be uninstalled first.

## ⚙ Requirements

- Android **10 (API 29) or newer**.
- A compatible device and graphics stack for the selected driver.
- **Root** access for root-based operations.
- **Shizuku** installed, activated and authorized for Shizuku-based operations.
- Sufficient free storage for driver archives and APK processing.

Not every operation is available on every device. GPU, Android implementation, root/Shizuku authorization and target-app compatibility can affect results. Back up important data and keep an original copy of an app before applying modifications.

## 🧰 Build from source

The repository's GitHub Actions workflow assembles the standalone project from pinned C and K reference sources, applies SynZhui integration changes, and builds the full debug APK.

For a reproducible build, use the automated workflow and the Android toolchain versions declared in the workflow.

## 🐛 Troubleshooting

| Problem | What to check |
|---|---|
| **App closes on launch** | Capture the Android crash log and attach the relevant `FATAL EXCEPTION` section to a [bug report](https://github.com/synarwars/SynaTools/issues). |
| **Driver does not appear** | Check that the archive is a supported driver bundle and matches the device GPU/API. |
| **Patch fails** | Verify the target APK, free storage, operation mode and Root/Shizuku authorization. |
| **Patched app will not install or launch** | Check package-signature conflicts, Android compatibility and whether the target app permits modified packages. |

When reporting an issue, include the SynZhui build/run, Android version, device/GPU, selected driver, operation mode and exact error log. **Never post private signing keys or personal data.**

## 🔐 Licenses & credits

SynZhui integrates and adapts code from independent upstream projects. Their copyright notices and license terms continue to apply to the corresponding portions:

- **C reference source:** [catsmoker/catsmoker-app](https://github.com/catsmoker/catsmoker-app) — **CC BY-NC-SA 4.0**.
- **K reference source:** [ulolol/Ka0SGFX](https://github.com/ulolol/Ka0SGFX) — **GNU AGPL-3.0**.
- **libadrenotools:** [bylaws/libadrenotools](https://github.com/bylaws/libadrenotools) — see its upstream license and notices.
- **liblinkernsbypass:** [bylaws/liblinkernsbypass](https://github.com/bylaws/liblinkernsbypass) — see its upstream license and notices.

Applicable upstream license texts and notices are preserved in the project under `LICENSES/` where required. SynZhui branding does not replace upstream attribution or license obligations. Review the included license files before redistributing modified builds.

## ❤️ Support development

<div align="center">

### [Donate via Saweria](https://saweria.co/synarwars)

**SynZhui · created by @synarwars**

</div>

---

<div align="center">
<sub>Independent Android project. Not affiliated with or endorsed by Android, Qualcomm, or the upstream projects listed above.</sub>
</div>
