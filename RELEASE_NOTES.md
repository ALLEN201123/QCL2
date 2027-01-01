# QCL 2 · Alpha 1.0.6 测试版

[全部版本与可用附件](https://github.com/ALLEN201123/QCL2/releases) · [上一版 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5)

**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 7

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](README_EN.md)

## 旧版游戏：单独打开手动选档

现在可以只开「手动选档」，把「旧版中文」和「旧版声音」都关掉，再从支持的游戏菜单保存、载入本地世界。不需要另装补丁，也不需要转换已有存档。

- 感谢 CreatorCSIE 的 [组件拆分提案](https://github.com/ALLEN201123/QCL2/pull/3)。本版额外修正了选档依赖声音包的问题，按实际成功装入的组件登记回调。某个可选组件缺失或摘要不符时，不会接管该项功能，其余可用组件仍能工作。
- 译文、字模和原有核心处理保持不变。继续支持 174 份文字配置，以及 25 个 Classic 和 19 个 Indev 的手动选档。`20100223` 包含在内，`20100227` 起不接管选档。
- 保留 1.0.5 的 Android 7 兼容修复。此次没有移植 CE 的输入或渲染代码，也不改写游戏 JAR。

### 安装包 / APK selection

先备份存档。请选与当前安装包架构相同的签名 APK 覆盖安装。**Android 7 只选 32 位 ARM 或 x86，不要选通用包。** 测试快照和发布页不是手机更新清单。

Choose one signed APK with the same ABI as your current installation. Android 7 requires the 32-bit ARM or x86 build, not Universal.

| 架构 | APK 文件名 | 最低系统 |
| --- | --- | --- |
| 32 位 Intel | `QCL2-Alpha-1.0.6-x86.apk` | Android 7.0 |
| 32 位 ARM | `QCL2-Alpha-1.0.6-arm.apk` | Android 7.0 |
| 64 位 ARM | `QCL2-Alpha-1.0.6-arm64.apk` | Android 8.0 |
| 64 位 Intel | `QCL2-Alpha-1.0.6-x86_64.apk` | Android 8.0 |
| 通用 | `QCL2-Alpha-1.0.6-universal.apk` | Android 8.0 |

**English:** The manual world picker now works with both Chinese text and legacy audio turned off. Text, saves, audio and human motion load independently. No new save format, dictionary download or change to the input or renderer libraries is required.

### 验证范围 / Test coverage

离线回归覆盖四种 ABI 的 756 组加载组合，其中 24 组只剩选档可用；另有 28 项保护检查。830 项旧版断言使用合成存档和模拟绘制环境，不代表已在所有游戏版本中实机游玩。

The offline suite exercises 756 loading combinations, including 24 picker-only cases, plus 28 guard checks. The legacy tests use synthetic worlds and simulated drawing. They do not certify real-device gameplay, audio output or sign-in.

## 安装前：登录与许可

维护者已收到二代 App ID 加入 Minecraft API 允许列表的通知。已确认二代允许公共客户端流。本页的签名 APK 已配置二代客户端 ID，源码包未写入该值。客户端 ID 是公开标识符，不是密钥。尚未用真实账号完成端到端登录测试。**仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请勿使用未验证身份进入游戏或访问服务器。

The maintainer reports that the QCL 2 App ID is allowlisted. Public client flows are enabled. The signed APKs include the public identifier, not a secret. The source package omits the value. Live sign-in is unverified. The offline path still does not verify ownership. Test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 测试前请备份

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

建议先确认启动器能正常打开、内置 Java 8 可用、横屏下侧栏可滚动到底，再用存档副本检查读写与重启后恢复。32 位 x86 不含 Java 25。部分原生库尚未达到 16 KiB 页对齐；实际声音、帧率与多人联机仍需真机验证。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

对应源码 / Source ZIP：`QCL2-Alpha-1.0.6-source.zip` · SHA-256：`SHA256SUMS.txt`

APK 签名证书 SHA-256 / APK signing certificate SHA-256：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · [Alpha 1.0.4](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.4) · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)
