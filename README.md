# SynZhui
Standalone Android app project.

- App name: SynZhui
- Launcher identity: SYNZ
- Credit: created by @synarwars
- Donation: https://saweria.co/synarwars

## Current scope
- Silver / black / lime interface with two horizontal home tiles.
- Vulkan, OpenGL ES and Universal driver archive inspection.
- ZIP / ADPKG inspector enumerates entries, native libraries and JSON metadata and displays meta.json.
- XTRAS starter utilities for device, storage and memory.
- GitHub Actions debug APK artifact.

## Implementation boundary
This is an initial standalone implementation, not a completed port of either reference app. Driver archive inspection is implemented; driver injection, APK patching, Shizuku/root workflows and the complete XTRAS feature set are not yet implemented. Injection requires tested device-specific routing and rollback. No third-party source trees or driver binaries are copied into this repository.

## Build
Run the SynZhui Android APK workflow in Actions or execute gradle assembleDebug with Android SDK installed.
