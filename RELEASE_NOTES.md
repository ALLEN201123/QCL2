# QCL 2 · Alpha 1.0.7 测试版

[全部版本与可用附件](https://github.com/ALLEN201123/QCL2/releases) · [上一版 1.0.6](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.6)

**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 8

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](README_EN.md)

## 选择渲染器与检查更新

- **长按「启动游戏」选择渲染器。** 横屏左侧选驱动，右侧看兼容范围、依赖和设备上是否有对应的库。窄屏点入详情。先预览，按「应用」才保存；关闭或取消不写设置。
- **区分单个版本和全局设置。** 首次指定渲染器会提示是否启用该版本的独立设置。改回「跟随全局」只让渲染器跟随全局，不会重置该版本的内存、Java 或按键。Android 7 固定使用 Holy-GL4ES。
- **不再按目录首字母判断远古版。** 优先读实例里的游戏版本。缺少渲染库不能应用，超出建议范围会要求确认。切换版本或刷新页面不再把未编辑的值写进配置。
- **检查更新显示已安装的版本。** 远端清单比本机旧时会重试备用入口；如果仍没有本机版本，会说明清单尚未收录，不把过期版本当作最新版。1.0.6 的中文、选档、音效、人类动作组件及原生渲染和输入库保持不变。

**建议的复测顺序：** 长按启动 → 选一项 → 取消，确认没有改设置。重新打开 → 选好后应用 → 在版本设置核对。若想取消独立选择，使用「跟随全局」再应用。只想更改默认渲染器时，请从全局设置进入。

### 安装包 / APK selection

先备份存档。请选与当前安装包架构相同的签名 APK 覆盖安装。**Android 7 只选 32 位 ARM 或 x86，不要选通用包。** 测试快照和发布页不是手机更新清单。

Choose one signed APK with the same ABI as your current installation. Android 7 requires the 32-bit ARM or x86 build, not Universal.

| 架构 | APK 文件名 | 最低系统 |
| --- | --- | --- |
| 32 位 Intel | `QCL2-Alpha-1.0.7-x86.apk` | Android 7.0 |
| 32 位 ARM | `QCL2-Alpha-1.0.7-arm.apk` | Android 7.0 |
| 64 位 ARM | `QCL2-Alpha-1.0.7-arm64.apk` | Android 8.0 |
| 64 位 Intel | `QCL2-Alpha-1.0.7-x86_64.apk` | Android 8.0 |
| 通用 | `QCL2-Alpha-1.0.7-universal.apk` | Android 8.0 |

### Changes

- **Long-press Play to choose a renderer.** Browse on the left and check library availability and compatibility on the right. Narrow screens open a detail view. Preview first, then tap Apply. Closing or cancelling discards the edits.
- **Keep settings separate.** Enabling an override requires confirmation. Following the global renderer again leaves per-version RAM, Java and controls intact. Android 7 keeps using Holy-GL4ES.
- **Custom folder names no longer decide the game era.** The picker reads game metadata first. Missing libraries block Apply; recommendations are advisory. Opening settings or switching instances no longer writes unedited values.
- **The update check identifies the installed build.** It retries a stale index via a second endpoint and distinguishes an unlisted build from an up-to-date one. The 1.0.6 text, save, audio and human-motion components and native input and renderer libraries are unchanged.

### 验证范围 / Test coverage

离线测试使用 Android 7.0、7.1、8.0 和 14 对应的测试环境，覆盖小屏、大字体、三种语言、取消、保存、配置冲突、更新包检查和旧版组件回归。可用标记表示找到了库文件，不代表具体 GPU 一定支持。尚未验证各型号真机上的游戏画面、帧率或真实账号登录。

Tests cover small screens, large fonts, three languages, persistence, conflicts and offline APK verification. Finding a library does not prove GPU compatibility. Gameplay, frame rates and live sign-in on physical devices remain unverified.

## 安装前：登录与许可

维护者已收到二代 App ID 加入 Minecraft API 允许列表的通知。已确认二代允许公共客户端流。本页的签名 APK 已配置二代客户端 ID，源码包未写入该值。客户端 ID 是公开标识符，不是密钥。尚未用真实账号完成端到端登录测试。**仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请勿使用未验证身份进入游戏或访问服务器。

The maintainer reports that the QCL 2 App ID is allowlisted. Public client flows are enabled. The signed APKs include the public identifier, not a secret. The source package omits the value. Live sign-in is unverified. The offline path still does not verify ownership. Test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 测试前请备份

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

建议先确认启动器能正常打开、内置 Java 8 可用、横屏下侧栏可滚动到底，再用存档副本检查读写与重启后恢复。32 位 x86 不含 Java 25。部分原生库尚未达到 16 KiB 页对齐；实际声音、帧率与多人联机仍需真机验证。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

对应源码 / Source ZIP：`QCL2-Alpha-1.0.7-source.zip` · SHA-256：`SHA256SUMS.txt`

APK 签名证书 SHA-256 / APK signing certificate SHA-256：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.6](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.6) · [Alpha 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · [Alpha 1.0.4](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.4) · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)
