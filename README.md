# SYNZHUI
### Android Graphics Toolkit · Driver Bundle Manager
**created by [@synarwars](https://github.com/synarwars)**

[![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/10) [![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/) [![Build](https://github.com/synarwars/SynaTools/actions/workflows/android.yml/badge.svg)](https://github.com/synarwars/SynaTools/actions/workflows/android.yml)

*A dark, minimal Android utility focused on graphics-driver bundles and device tools.*

---
## Overview
SynZhui is an Android 10 (API 29) and newer application foundation for managing and examining graphics-driver packages. Its interface uses a black, silver, and light-green palette, with two primary workspaces: **Driver Patch** and **XTRAS**.

The project is being developed as a clean, standalone implementation. The supplied reference archives are used to understand expected workflows and package formats; their source code is not copied into this repository.

## Main workspaces
### Driver Patch
The driver workspace is designed around complete driver packages rather than a single Vulkan shared library.
- **Vulkan** — inspect Vulkan driver packages and their native libraries.
- **OpenGL ES** — inspect EGL, GLES, hardware abstraction, and supporting files.
- **Universal** — inspect bundles for Adreno and non-Adreno GPU families.
- **Whole-archive view** — enumerate .so, .json, metadata, firmware, XML, scripts, and other companion assets.
- **Metadata review** — display meta.json / manifest.json previews where included.
- **Safety checks** — bounded archive entry count and size, unsafe-path and duplicate detection, ELF ABI hints, SHA-256 integrity fingerprint, recovery-installer detection, and read-only script-risk inspection. Installer scripts are never executed.
- **APK patch / rollback** — patch a base APK with a compatible arm64 Vulkan HAL bundle, preserve its original AppComponentFactory, embed native hook libraries and the complete driver archive, re-sign with the existing PKCS12 identity, re-sign selected split APKs, install through Android PackageInstaller, and remove the SynZhui bootstrap later.
- **ZIP / ADPKG selection** — select supported archive containers through Android's document picker.
- **Community catalog** — browse recent releases from five Adreno/Turnip sources and a Mali/PanVK source, then download archives to private app storage.
- **Local driver library** — import complete ZIP / ADPKG packages and calculate SHA-256 before review.

> Current implementation status: archive selection and inspection are implemented as the first functional layer. This is not yet a device driver injector. Installing or replacing graphics drivers requires a validated device-specific backend, correct partition and vendor layout handling, root/Shizuku integration, and a rollback path. The app does not claim that merely selecting an archive applies a driver.

### XTRAS
The XTRAS workspace is the home for device utilities. The current baseline includes:
- Android version, SDK, device and model information.
- GPU / SoC property diagnostics and ABI reporting for package compatibility checks.
- Available-memory and low-memory status.
- Display resolution, density and refresh-rate diagnostics.
- Battery temperature and Android thermal-status diagnostics.
- Root / Shizuku permission diagnostics; this only checks access and never changes system files.
- Clear SynZhui temporary cache only.
- A shortcut to Android storage settings.
- Installed-app/game library with launch, app details, force-stop, ART speed-profile compile, memory-trim hints, and per-app ANGLE selection (Root/Shizuku where required).
- CPU/RAM and CPU governor diagnostics, audio stream volume controls, refresh-rate/animation/resolution/DPI controls, and custom Private DNS settings.
- Floating FPS/CPU/RAM/thermal overlay (FPS requires SurfaceFlinger shell access), configurable crosshair overlay, generic game configuration editor, Magisk property-profile ZIP builder, cache trimming, audio controls, CPU governor tools, display resolution/DPI, Private DNS, and graphics log capture.
- External Tasker / MacroDroid game-start and game-stop broadcast actions.
- Shizuku UserService-backed command execution with Root fallback.

Additional system-level operations will only be marked complete after implementation and device testing. Android does not allow an ordinary application to arbitrarily clear another application's cache or flush system RAM.

## Compatibility
| Item | Baseline |
|---|---|
| Android version | Android 10+ |
| Minimum SDK | API 29 |
| Compile SDK | API 35 |
| Language | Kotlin |
| Build | Gradle + Android Gradle Plugin |
| CPU / GPU support | Package inspection is architecture-agnostic; applying drivers is not yet implemented |
| Permissions | Storage access through Android's system document picker |

Compatibility of an individual driver package depends on its ABI, Android vendor implementation, GPU family, kernel/userspace interface, and package-specific requirements. Android 10+ support does not mean every driver bundle is compatible with every device.

## Build APK
1. Open the **Actions** tab.
2. Select **SynZhui Android APK**.
3. Choose **Run workflow**, or push a change to main.
4. Wait for the build job to complete.
5. Download the **SynZhui-debug** artifact from the completed run.

A debug APK is for testing. It is not a release-signed production APK.

## Roadmap
- [x] Standalone Android application foundation
- [x] Android 10+ minimum SDK target
- [x] Dark silver / black / lime interface foundation
- [x] Driver archive picker and whole-archive inventory
- [x] Bounded read-only package analysis and unit tests
- [x] Shizuku permission setup and Root availability diagnostics
- [x] Vulkan, OpenGL ES, and Universal inspection entry points
- [x] Basic device and memory information
- [x] GitHub Actions APK artifact workflow
- [ ] Complete driver package validation per GPU family and ABI
- [ ] Privileged driver deployment backend with explicit permission handling
- [ ] Device-specific driver deployment and rollback
- [x] Per-app arm64 Vulkan APK bootstrap patcher and manifest rollback workflow
- [ ] On-device compatibility testing across Adreno, Mali/PanVK and additional Vulkan HALs
- [ ] FPS frame-time telemetry and remaining advanced game-specific configuration integrations
- [ ] Release build, installation testing, and verified device matrix

## Credits
Created by **[@synarwars](https://github.com/synarwars)**.
Support development: [Saweria](https://saweria.co/synarwars)

## License
The project license has not yet been selected. Until a license file is added, do not assume that this repository grants permission to redistribute or reuse its code.