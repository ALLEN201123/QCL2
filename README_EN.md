# QCL 2 · Quanta Craft Launcher 2

<img align="right" width="76" alt="Provisional QCL 2 icon" src="qcl2-preview.svg">

An open-source Android launcher for Minecraft: Java Edition. Manage Java runtimes, bring worlds over from QCL 1, and keep multiple saves for early game versions.

[简体中文](README.md) · [Release notes](RELEASE_NOTES.md) · [Accounts and data](docs/qcl2/ACCOUNT_ACCESS.md) · [Build and test](docs/qcl2/BUILD.md)

> **NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
>
> [ALLEN201123](https://github.com/ALLEN201123) independently maintains, publishes and takes responsibility for QCL 2. [Contact the maintainer via a public project ticket](https://github.com/ALLEN201123/QCL2/issues/new/choose).

## Alpha 1.0.7 · Test build · `versionCode 8`

**[Find a build on GitHub Releases](https://github.com/ALLEN201123/QCL2/releases)** · [1.0.7 installation notes and signing certificate](RELEASE_NOTES.md) · [Previous release: 1.0.6](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.6)

**Android 7 requires a 32-bit ARM or x86 build, not Universal.** Most phones running Android 8 or later use ARM64. Back up your worlds, then update in place using the same architecture and signing certificate.

| Device | APK | Android |
| :-- | :-- | :-- |
| Most Android phones | `QCL2-Alpha-1.0.7-arm64.apk` | 8.0+ |
| 32-bit ARM phones | `QCL2-Alpha-1.0.7-arm.apk` | 7.0+ |
| 32-bit Intel devices or emulators | `QCL2-Alpha-1.0.7-x86.apk` | 7.0+ |
| 64-bit Intel devices or emulators | `QCL2-Alpha-1.0.7-x86_64.apk` | 8.0+ |
| Unsure of architecture | `QCL2-Alpha-1.0.7-universal.apk` | 8.0+ |

The table identifies the matching **1.0.7** file. Only install a build actually attached to its release or supplied by the maintainer. Check the name and SHA-256 before installing. **Tools → Check for updates** uses a separate published index; this source snapshot does not push an update.

### What changed

- **Long-press Play to choose a renderer.** Browse on the left and check library availability and compatibility on the right. Narrow screens open a detail view. Preview first, then tap Apply. Closing or cancelling discards the edits.
- **Keep settings separate.** Enabling an override requires confirmation. Following the global renderer again leaves per-version RAM, Java and controls intact. Android 7 keeps using Holy-GL4ES.
- **Custom folder names no longer decide the game era.** The picker reads game metadata first. Missing libraries block Apply; recommendations are advisory. Opening settings or switching instances no longer writes unedited values.
- **The update check identifies the installed build.** It retries a stale index via a second endpoint and distinguishes an unlisted build from an up-to-date one. The 1.0.6 text, save, audio and human-motion components and native input and renderer libraries are unchanged.

**Upgrading from 1.0.6?** Install the same variant over your current copy. Do not uninstall or clear app data.

### Sign-in and licensing

**Microsoft sign-in:** The maintainer reports that the QCL 2 App ID was added to the Minecraft API allowlist. This is not a product endorsement. The maintainer-signed 1.0.7 APKs are already configured. Players do not need to enter a client ID. Its value is not in the source tree. Live sign-in is unverified. An offline launch path still does not verify ownership. **A local account is not a game license.**

The APK does not include the game client or grant a license. Playing requires a valid Java Edition entitlement, authentication and ownership verification. Obtain game files only from authorized sources. See [account details](docs/qcl2/ACCOUNT_ACCESS.md), the [Minecraft EULA](https://www.minecraft.net/en-us/eula) and [Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines).

### Versions and installation

**[All releases, including previews](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.6](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.6) · [Alpha 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · [Alpha 1.0.4](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.4) · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)

These builds are marked **Pre-release**, not stable. If a stable-only view looks empty, open the release list above.

Use **arm (armeabi-v7a)** on 32-bit ARM phones, or **x86** on 32-bit Intel devices. These two standalone APKs require Android 7.0 (API 24) or later and use Holy GL4ES on Nougat. **arm64, x86_64 and universal** still require Android 8.0 (API 26). Game compatibility also depends on the JVM, memory and GPU.

**Back up your worlds first.** Local debug builds use a different signature. Do not delete your only copy to install this preview. Uninstalling removes app-specific storage and the private Classic save registry. A `.mine` file alone cannot restore that registry.

**Settings → Liquid glass** is off by default. Find earlier previews under **Settings → About → All releases**.

## Migrating from QCL 1

> The screenshots below illustrate earlier test builds. Layouts differ in this release.

1. Choose shared storage (`QCL2/.minecraft`) or app-specific storage, which does not need broad file access. The APK includes Java 8, 17, 21 and 25, except Java 25 on 32-bit x86.
2. Close the game, make a separate backup and choose **Tools → Import from QCL 1**. Select the old `.minecraft` folder or its parent. Only saves are selected by default. Check file counts and sizes before copying.
3. Existing worlds are not overwritten. If an isolated world has no matching version, it goes to shared saves with the original version in its name. The destination is always the default QCL 2 library. Cancelling keeps completed copies. Launcher accounts, login tokens, controller layouts and renderer settings are not imported.
4. Restore a snapshot under a new name. Local snapshots in `QCL2/snapshots` are not off-device backups.

[Migration panel](docs/qcl2/migration.png) · [Tools](docs/qcl2/tools.png) · [English UI sample with a local test account](docs/qcl2/home-en.png)

## Early versions

| Save a world | Load an earlier copy |
| :-- | :-- |
| ![QCL 2 save dialog in Chinese](docs/qcl2/worlds-save.png) | ![QCL 2 backup history in Chinese](docs/qcl2/worlds-history.png) |

- **Chinese patch:** Simplified Chinese, glyphs only, or off. It matches 174 original client fingerprints. The startup component does not rewrite the game JAR or replace game classes.
- **World picker:** A separate control for 25 Classic and 19 Indev clients through **20100223**. From 20100227 onward the picker stays off. Overwriting requires confirmation and preserves the previous copy.

[Version list](tools/qcl2zh/test/clients.tsv) · [Recovery guide in Chinese](docs/qcl2/中文补丁与手动选档.md) · [Runtime components](tools/qcl2zh/README.md)

## Updates and limitations

- **Tools → Check for updates** lets you check manually or turn off startup checks. QCL 2 uses its own [release index](https://github.com/ALLEN201123/QCL2/blob/main/docs/releases/qcl2_version.json). It verifies package name, version, length, digest and signing certificate before requesting Android installation approval.
- The UI supports English, Simplified Chinese, Traditional Chinese and the system language. Screenshots are from Android 14 UI tests. Vanilla, Fabric and Quilt installer tests use simulated responses. Neither the screenshots nor those tests demonstrate live account access or gameplay.
- Some native libraries lack 16 KiB page alignment. Physical-device GPU, mouse and multiplayer testing remain outstanding. Terracotta multiplayer is restricted to mainland China.
- Tickets are public. Remove contact details, account identifiers, device codes, tokens, private paths and server addresses. Do not attach full logs, settings or worlds.

## Source and license

Mouse, touch, virtual controls, JNI, LWJGL and native rendering come from **QCL 1.7.6**, not QCL-CE. The Nougat mouse fallback, text input changes and x86 unpacker are pinned separately. Only the numeric fallback for missing version metadata draws on CE; explicit snapshot metadata takes precedence. [Input verification](tools/verify_input.py)

The launcher code is licensed under [GNU GPL-3.0](LICENSE). APK redistribution requires corresponding source. The license does not grant rights to the game or third-party assets. See [third-party notices](THIRD_PARTY_NOTICES.md).

### Related projects

- [HMCL](https://github.com/HMCL-dev/HMCL) / [HMCL-PE](https://github.com/Tungs-HMCL/HMCL-PE): historical origin (code base of 1.1.0 and earlier)
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) / [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android): JVM launch and LWJGL port
- [Boat](https://github.com/AOF-Dev/Boat): another launch backend and lwjgl2 port
- [FoldCraftLauncher (FCL)](https://github.com/FCL-Team/FoldCraftLauncher): reference for the launch / render / input / runtime architecture since 1.1.1
- [Terracotta](https://github.com/burningtnt/Terracotta) + [EasyTier](https://github.com/EasyTier/EasyTier): multiplayer networking
- [GL4ES](https://github.com/ptitSeb/gl4es) / [NG-GL4ES](https://github.com/ShirosakiMio/NG-GL4ES): OpenGL → GLES translation
- [authlib-injector](https://github.com/yushijinhun/authlib-injector): third-party authentication
- [BMCLAPI](https://bmclapi2.bangbang93.com/): download mirror
