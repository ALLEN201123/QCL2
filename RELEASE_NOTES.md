# QCL 2 · Alpha 1.0.5 公开测试版

[GitHub Release](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · [对应源码标签](https://github.com/ALLEN201123/QCL2/tree/qcl2-alpha-1.0.5) · 2027-01-01 UTC

**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 6

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](README_EN.md)

## Android 7：先备份，再覆盖安装

- **x86 Java 8 停在 7/8**：内置解包工具换为同一份 JRE 8 内的 PIE 版本。旧版不能执行的文件不再参与解包。仍然检查运行环境完整性，不跳过校验。旧版出现报错时可直接更新，不用清除数据。
- **账户列表崩溃**：列表表头先换成 ListView 接受的布局参数。
- **微软登录**：本页的签名 APK不要求玩家填写应用 ID。自行编译、未配置 ID 的 Alpha 在 Android 7.0/7.1 打开测试输入框时不再调用 Android 8 才提供的接口。
- **游戏窗口开启前退出**：仅在 Android 8+ 注册指针捕获接口。7.x 使用普通鼠标事件；首次移动、切换设备或切换视角时不沿用上一次的位移。
- **远古版**：7.x 为 `files.betacraft.uk` 和 `zkitefly.github.io` 补充 ISRG 公共根证书，保留证书与域名验证。只合并四组经摘要核对的 PC/RD 重复项。搜索 `pc-161148` 也能找到 `rd-161348`，不改存档或已安装版本。
- **沿用 1.0.4**：中文词典、字模仍打包在原版 `bridge.jar` 内，加载代码、注入库和存档界面均未替换。人类动作与渲染器修复同样保留。

### 安装包 / APK selection

先备份存档，再从下面选择一个匹配设备架构的 APK。**Android 7 只选 32 位 ARM 或 x86，不要下载通用包。** 二代用户也可从「工具 → 检查更新」查看[当前更新清单](docs/releases/qcl2_version.json)中的可用版本。

Download **one** APK for your device. Android 7 requires the 32-bit ARM or x86 build, not Universal.

| 架构 | APK 文件名 | 最低系统 |
| --- | --- | --- |
| 32 位 Intel | [QCL2-Alpha-1.0.5-x86.apk](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-x86.apk) | Android 7.0 |
| 32 位 ARM | [QCL2-Alpha-1.0.5-arm.apk](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-arm.apk) | Android 7.0 |
| 64 位 ARM | [QCL2-Alpha-1.0.5-arm64.apk](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-arm64.apk) | Android 8.0 |
| 64 位 Intel | [QCL2-Alpha-1.0.5-x86_64.apk](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-x86_64.apk) | Android 8.0 |
| 通用 | [QCL2-Alpha-1.0.5-universal.apk](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-universal.apk) | Android 8.0 |

**English:** Fixes the Java 8 setup failure on x86, the account header crash and the Android 7 input class-loading error. Adds archive-specific TLS compatibility on Nougat, and deduplicates four verified early client pairs. The 1.0.4 translation bundle and save, sound and animation code are unchanged. Back up your worlds before installing over your current build. If Tools → Check for updates does not offer this release, use the matching APK above. Provisioned APKs skip the client ID prompt. Unconfigured developer builds now guard the Android 8 autofill call on Android 7.

### 验证范围 / Test coverage

Android 7.0 x86 模拟器上，1.0.4 首装复现 Java 8 校验停在 7/8，保留数据覆盖安装 1.0.5 后进入首页。Android 7.1.1 x86 模拟器全新安装也进入首页。两台模拟器均通过冷启动和账户页三轮开关测试。以上结果不等于真机游戏或微软账号登录已通过。

On x86 emulators, Android 7.0 recovered from the 1.0.4 setup failure after an in-place upgrade. A fresh Android 7.1.1 install also reached the home screen. Both passed a cold start and three account-screen cycles. This does not verify gameplay or live sign-in.

## 安装前：登录与许可

维护者已收到二代 App ID 加入 Minecraft API 允许列表的通知。已确认二代允许公共客户端流。本页的签名 APK 已配置二代客户端 ID，源码包未写入该值。客户端 ID 是公开标识符，不是密钥。尚未用真实账号完成端到端登录测试。**仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请勿使用未验证身份进入游戏或访问服务器。

The maintainer reports that the QCL 2 App ID is allowlisted. Public client flows are enabled. The signed APKs include the public identifier, not a secret. The source package omits the value. Live sign-in is unverified. The offline path still does not verify ownership. Test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 测试前请备份

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

建议先确认启动器能正常打开、内置 Java 8 可用、横屏下侧栏可滚动到底，再用存档副本检查读写与重启后恢复。32 位 x86 不含 Java 25。部分原生库尚未达到 16 KiB 页对齐；实际声音、帧率与多人联机仍需真机验证。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

[对应源码 / Source ZIP](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-source.zip) · [文件校验 / SHA256SUMS.txt](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/SHA256SUMS.txt)

APK 签名证书 SHA-256 / APK signing certificate SHA-256：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.4](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.4) · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)
