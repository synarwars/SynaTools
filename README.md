# SynZhui

**SynZhui** is a standalone Android app with two separate workspaces:

- **Driver Patch** — the K-derived graphics-driver workflow, APK patcher, driver catalog, root zero-patch and Shizuku paths.
- **XTRAS** — the complete C-derived gaming and system toolkit, keeping its existing feature screens and layout.

The launcher label is **SYNZ**. The home screen shows **SynZhui** and **created by @synarwars**. Donate opens https://saweria.co/synarwars.

## Build

GitHub Actions assembles the two source trees, applies SynZhui package and branding integration, and builds the full debug APK. Download the **SynZhui-debug** artifact from the Actions run.

## Graphics paths

- Vulkan uses the K-derived custom Vulkan driver patching pipeline.
- OpenGL ES is routed through the ANGLE path provided by the K source.
- Universal mode removes the Adreno-only catalog filter for generic Vulkan driver bundles.

OpenGL ES through ANGLE is not the same mechanism as replacing a vendor's native GLES implementation. Native GLES vendor-library injection is not claimed by this build.

## Licensing

The C-derived source remains subject to its original CC BY-NC-SA 4.0 terms. The K-derived source remains subject to AGPL-3.0. The original license texts are preserved in the generated project under `LICENSES/`; SynZhui branding does not replace upstream copyright or license obligations.

## Platform

Android 10 (API 29) and newer. Root and Shizuku operations depend on the device and OS environment.
