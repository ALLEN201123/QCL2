# QCL 2 · Alpha 1.0.0

<img align="right" width="80" alt="Provisional app icon" src="qcl2-preview.svg">

**[Public Alpha downloads](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)** · [Report an issue](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) · [Checksums](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/SHA256SUMS.txt)

Choose **one** APK: [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm64.apk) (most phones) · [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm.apk) · [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86_64.apk) · [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86.apk) · [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-universal.apk) (unsure).
Back up worlds first. A local debug build has a different signature; never delete its data to make room for this test.

An Android launcher built on the QCL 1.7.6 game engine. This preview installs **alongside QCL 1**, not over it. The icon is provisional. [简体中文](README.md) · [Build and test](docs/qcl2/BUILD.md)

![QCL 2 English home with sample account and version](docs/qcl2/home-en.png)

## Early game versions

Open **Tools → World picker** to use the native picker for 25 Classic and 19 Indev clients through 20100223. Use the in-game Save level or Load level menu. Save as never silently replaces a world. Overwriting keeps an earlier copy. Loading a backup does not replace a file. No Infdev client gets this picker.

The separate Chinese patch control supports Simplified Chinese, Chinese glyphs only and Off. It matches 174 original client fingerprints. The launcher passes a startup-only JVMTI option to its bundled JVM, without replacing game classes or modifying the client JAR. Use a separate clean installation if an old patch has modified the JAR. Classic files must be registered saves from this installation and the same client version.

[Profiles](tools/qcl2zh/test/clients.tsv) · [Guide and screenshots (Chinese)](docs/qcl2/中文补丁与手动选档.md)

## Getting started

Use Android 8.0 or later. Choose **arm64** on most current phones, **universal** when unsure, or a matching **arm**, **x86_64** or **x86** build. All variants use `com.qcl.launcher.v2`, version code 1 and the same dedicated QCL 2 release certificate.

1. Pick shared storage (`QCL2/.minecraft`) or app-specific storage. No broad file access is required for the latter, but uninstalling removes that library. Install the embedded runtimes. Java 8, 17, 21 and 25 are included except Java 25 on 32-bit x86.
2. Select **Install game** or **Import from QCL 1**. After setup, select a version and account. Long-press the avatar to switch accounts.
3. The tools panel offers world snapshots, disk usage, diagnostics, Java, touch controls, download tasks, language and updates. English and both Simplified and Traditional Chinese are available.

### Migration

Close the game and make an independent backup first. Select the old `.minecraft` directory or its parent. Only worlds are selected by default. Version-isolated worlds without an installed target are copied to the shared saves directory with the original version in their names. Preview the file count and space requirements before confirming. Conflicts are skipped, completed items are retained on cancellation and the source is not deleted. The destination is always the default QCL 2 library.

Import only trusted versions, libraries and mods. Launcher credentials, controller layouts and renderer settings are not imported. Restoring a world snapshot creates a separately named copy. Snapshots in `QCL2/snapshots` are local files, not off-device backups.

### Engine and community contributions

The mouse, touch, virtual controller, JNI, LWJGL and native rendering paths are from QCL 1.7.6, **not QCL-CE**. See `tools/verify_input.py` for the source and packaged payload checks. Thanks to WEEB123321 for QCL-CE and the merge proposal. A small numeric version classification rule was adapted with explicit metadata taking precedence. The rest of the new storage and download logic was written separately. Only part of the CE source was available.

### Preview limits

The Microsoft device-code flow needs an approved public application ID. This build has none provisioned. Use the Alpha prompt or set `QCL2_OAUTH_CLIENT_ID` at build time. Never enter a password or client secret into the launcher. **Tools → Check for updates** uses the [QCL 2 release index](docs/releases/qcl2_version.json). Startup checks are optional. An APK is installed only after verification and Android confirmation. Some native libraries are not 16 KiB page aligned. Screenshots are from offline Android 14 tests. Installer tests use synthetic HTTP responses. No live sign-in, device input, GPU gameplay or production rollout is claimed.

## 📜 License

Licensed under **[GNU GPL-3.0](LICENSE)**. Distributing an APK requires providing the corresponding source.

Third-party components and their licenses are listed in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

---

## 🤝 Credits

- [HMCL](https://github.com/HMCL-dev/HMCL) / [HMCL-PE](https://github.com/Tungs-HMCL/HMCL-PE): historical origin (code base of 1.1.0 and earlier)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) / [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android): JVM launch and LWJGL port
- [Boat](https://github.com/AOF-Dev/Boat): another launch backend and lwjgl2 port
- [FoldCraftLauncher (FCL)](https://github.com/FCL-Team/FoldCraftLauncher): reference for the launch / render / input / runtime architecture since 1.1.1
- [Terracotta](https://github.com/burningtnt/Terracotta) + [EasyTier](https://github.com/EasyTier/EasyTier): multiplayer networking
- [GL4ES](https://github.com/ptitSeb/gl4es) / [NG-GL4ES](https://github.com/ShirosakiMio/NG-GL4ES): OpenGL → GLES translation
- [authlib-injector](https://github.com/yushijinhun/authlib-injector): third-party authentication
- [BMCLAPI](https://bmclapi2.bangbang93.com/): download mirror

---

## ⚠️ Disclaimer

- QCL is an independent third-party project, not affiliated with, endorsed by, or authorized by Mojang Studios or Microsoft.
- Multiplayer (Terracotta) is restricted to mainland China.
