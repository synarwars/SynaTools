# SynZhui

Standalone Android graphics and system utility project.

- App name: SynZhui
- Launcher label: SynZ
- Attribution: created by @synarwars
- Donation: https://saweria.co/synarwars

## Independent implementation
Reference archives inform expected workflows; their application source trees, branding assets, signing material and documentation are not copied into this repository.

Current foundation:
- Silver/black UI with light-green accents.
- Horizontal two-card home navigation: Driver Patch and XTRAS.
- Vulkan, OpenGL ES and Universal driver workspaces.
- ZIP inspection and complete safe extraction preserving companion .so, JSON, metadata and directory structure.
- Root status and RAM cache flush utility.
- Donation link.

## Build
Run gradle assembleDebug or use the Android APK workflow. The workflow uploads the debug APK as a build artifact.

## Driver deployment
Archive inspection and staging are implemented. Actual system deployment needs verified per-device ABI, vendor partition layout, driver namespace and Android GraphicsEnvironment compatibility. The app does not guess a destination for arbitrary binary bundles.