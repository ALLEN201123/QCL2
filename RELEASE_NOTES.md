# QCL 2 · Alpha 1.0.8 测试版

[全部版本与可用附件](https://github.com/ALLEN201123/QCL2/releases) · [上一版 1.0.7](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.7)

**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 9

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](README_EN.md)

QCL2: 保存及载入页新增历史存档、恢复与逐条删除；修复文字对比度和本机开服；支持应用内微软登录、Starling 入口与发布页更新检查。Back up worlds before updating. Android 7: arm or x86 only.

## 本版变化

- **存档可找回。** 在支持手动选档的 25 个 Classic 和 19 个 Indev 版本（含 `in-20100223`），保存和载入面板都有「历史存档」和逐条「删除」。删除当前存档先移入历史，覆盖也会保留原文件。可以直接载入旧进度、恢复为新文件，或确认后永久删除选中的那一份。
- **修复文字与背景同色。** 账户名、列表及输入框跟随所在面板配色；切换日夜主题或更换背景后，动态加载的文字也会检查对比度。
- **本机开服。** 修复生成 `server.properties` 失败的问题。创建页可重试、取消并查看下载进度。首次启动服务器前需自行阅读并确认 EULA。
- **应用内 Microsoft 登录。** 在同一窗口查看设备码和微软授权页。可手动选择系统浏览器或使用另一台设备；只在微软页面完成自己发起的授权。
- **Starling · Rust。** 在首页或工具面板选择中文正式版、中文测试版或上游原版，核验安装包后由系统安装。可打开、诊断、导入文件或查看目录。需 Android 8+；它是独立应用，不共享 QCL 账户和存档。
- **检查更新。** 新版会读取 GitHub Releases（含预发布）和兼容清单。旧客户端仍依赖旧入口；若仍见 1.0.0，请从发布附件选择同架构 APK 覆盖安装。

### 安装包 / APK selection

先备份存档。请选与当前安装包架构相同的签名 APK 覆盖安装。**Android 7 只选 32 位 ARM 或 x86，不要选通用包。** 

Choose one signed APK with the same ABI as your current installation. Android 7 requires the 32-bit ARM or x86 build, not Universal.

| 架构 | APK 文件名 | 最低系统 |
| --- | --- | --- |
| 32 位 Intel | `QCL2-Alpha-1.0.8-x86.apk` | Android 7.0 |
| 32 位 ARM | `QCL2-Alpha-1.0.8-arm.apk` | Android 7.0 |
| 64 位 ARM | `QCL2-Alpha-1.0.8-arm64.apk` | Android 8.0 |
| 64 位 Intel | `QCL2-Alpha-1.0.8-x86_64.apk` | Android 8.0 |
| 通用 | `QCL2-Alpha-1.0.8-universal.apk` | Android 8.0 |

### Changes

- **World history.** Save and Load have per-world Delete and History controls for 25 Classic and 19 Indev clients through `in-20100223`. Deleting a current save moves it to history. Overwriting keeps a copy. Load an older version directly, restore it under a new name, or permanently delete one selected copy after confirmation.
- **Readable text.** Account names, list rows and input fields use the panel palette. Late-loading rows check contrast when switching themes or backgrounds.
- **Local servers.** Fixed a failure writing `server.properties`. Creation shows download progress and can be cancelled or retried. Review the EULA before starting a server for the first time.
- **Microsoft sign-in.** The device code and Microsoft-hosted page appear side by side. A system browser or a second device remains optional. Only confirm requests you initiated.
- **Starling · Rust.** Choose a Chinese stable, Chinese beta or upstream build from Home or Tools. QCL verifies the package before opening the system installer. Launch it, open diagnostics, import a file or view game files. Requires Android 8+. Accounts and worlds are separate.
- **Updates.** QCL checks GitHub Releases, including previews, and its compatibility index. Older builds still rely on the index. If they show 1.0.0, install the matching signed APK from the release over the current app.

### 验证范围 / Test coverage

离线检查覆盖 Android 7.0、7.1、8.0、14 的兼容逻辑和安装包。虚拟机已测试存档面板、微软授权页显示与取消、原版服务端创建和 Starling 上游版进入首次设置。存档测试使用独立测试数据，不代表所有旧版游戏都已实际运行。未用真实账号完成登录，未验证外网联机或 Starling 进世界游玩。

Offline checks cover Android 7.0, 7.1, 8 and 14 compatibility. Emulator checks include the world picker with generated fixtures, Microsoft page display and cancellation, vanilla server creation, and upstream Starling setup. Full account sign-in, public multiplayer and in-world Starling play remain unverified.

## 安装前：登录与许可

维护者已收到二代 App ID 加入 Minecraft API 允许列表的通知。已确认二代允许公共客户端流。本页的签名 APK 已配置二代客户端 ID，源码包未写入该值。客户端 ID 是公开标识符，不是密钥。尚未用真实账号完成端到端登录测试。**仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请勿使用未验证身份进入游戏或访问服务器。

The maintainer reports that the QCL 2 App ID is allowlisted. Public client flows are enabled. The signed APKs include the public identifier, not a secret. The source package omits the value. Live sign-in is unverified. The offline path still does not verify ownership. Test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 测试前请备份

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

建议先确认启动器能正常打开、内置 Java 8 可用、横屏下侧栏可滚动到底，再用存档副本检查读写与重启后恢复。32 位 x86 不含 Java 25。部分原生库尚未达到 16 KiB 页对齐；实际声音、帧率与多人联机仍需真机验证。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

对应源码 / Source ZIP：`QCL2-Alpha-1.0.8-source.zip` · SHA-256：`SHA256SUMS.txt`

APK 签名证书 SHA-256 / APK signing certificate SHA-256：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.7](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.7) · [Alpha 1.0.6](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.6) · [Alpha 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · [Alpha 1.0.4](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.4) · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)
