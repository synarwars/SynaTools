# SynZhui

**SynZhui** is a standalone Android app with two separate workspaces:

- **Driver Patch** — the K-derived graphics-driver workflow, APK patcher, driver catalog, root zero-patch and Shizuku paths.
- **XTRAS** — the complete C-derived gaming and system toolkit, keeping its existing feature screens and layout.

The launcher label is **SYNZ**. The home screen shows **SynZhui** and **created by @synarwars**. Donate opens https://saweria.co/synarwars.

## Graphics paths

- **Vulkan:** K-derived custom Vulkan driver patching and APK injection.
- **OpenGL ES:** the existing K-derived ANGLE route, which translates OpenGL ES calls through the selected Vulkan driver.
- **Universal:** disables the Adreno-only compatibility filter so generic Vulkan driver bundles can be used on supported non-Adreno GPUs.

ANGLE routing is not the same as replacing the device's native vendor GLES libraries. Native GLES vendor-library injection is not claimed by this build.

Driver archives are retained as complete ZIP bundles. The app stages the full archive and extracts its sidecar files (metadata, JSON, libraries and related files) rather than reducing every archive to one Vulkan `.so`.

## Build

GitHub Actions assembles the C source release and K source tree, applies SynZhui package/branding integration, and builds the full debug APK. Download the **SynZhui-debug** artifact from the Actions run.

## Licensing

The C-derived source remains subject to its original CC BY-NC-SA 4.0 terms. The K-derived source remains subject to AGPL-3.0. The original license texts are preserved in the generated project under `LICENSES/`; SynZhui branding does not replace upstream copyright or license obligations.

## Platform

Android 10 (API 29) and newer. Root and Shizuku operations depend on the device and OS environment.
