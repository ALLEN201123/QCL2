# QCL 2 · Alpha 1.0.3 公开测试

**运行 Android 7.0 / 7.1 的 32 位 ARM 手机现在可以安装 QCL 2 了。** 请下载 arm 包；32 位 Intel 设备请选 x86。Android 7 不要选 Universal。

**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 4 · Pre-release

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](https://github.com/ALLEN201123/QCL2/blob/main/README_EN.md)

## 下载 / Downloads

| 设备 | 安装包 | 最低 Android |
| :-- | :-- | :-- |
| 大多数安卓手机 | [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/QCL2-Alpha-1.0.3-arm64.apk) | 8.0+ |
| 32 位 ARM 手机 | [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/QCL2-Alpha-1.0.3-arm.apk) | 7.0+ |
| 32 位 Intel 设备或模拟器 | [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/QCL2-Alpha-1.0.3-x86.apk) | 7.0+ |
| 64 位 Intel 设备或模拟器 | [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/QCL2-Alpha-1.0.3-x86_64.apk) | 8.0+ |
| 不确定架构 | [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/QCL2-Alpha-1.0.3-universal.apk) | 8.0+ |

[源码 ZIP](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/QCL2-Alpha-1.0.3-source.zip) · [SHA-256 校验表](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.3/SHA256SUMS.txt) · [对比上一版](https://github.com/ALLEN201123/QCL2/compare/qcl2-alpha-1.0.2...qcl2-alpha-1.0.3)

**English:** 32-bit ARM joins x86 on Android 7.0 and 7.1. Choose **arm** for 32-bit ARM or **x86** for 32-bit Intel. The 64-bit and universal APKs require Android 8.0 or newer. This is a manual GitHub update. Back up your worlds before installing.

## 改了什么

- ARMv7 独立包最低安装要求从 API 26 调整为 API 24。Android 7.x 使用 Holy GL4ES，保留 Java 文件和时间接口的兼容处理。其他架构的最低版本不变。
- 五个包已核对签名、架构和最低系统版本。Android 7.0 / 7.1 的 ARM、x86 离线测试覆盖启动检查、旧版选档和部分横屏界面；不等于真机实测。可运行的游戏版本仍取决于 Java、内存和显卡驱动。
- 中文与手动选档沿用上版：174 个客户端指纹、25 个 Classic 和 19 个 Indev 选档配置。支持到 20100223，20100227 起不接管。此次未包含新一轮翻译和别名试验。
- 本次只发布 GitHub 预发布版，未切换应用内更新清单。旧版本附件保持不变。

## 安装前：登录与许可

App ID 申请已提交，尚未确认获批。**本版未内置获批的 Microsoft 客户端 ID，仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请将本次测试限于启动器本身，不要使用未验证身份进入游戏或访问服务器。

This build has no approved Microsoft client ID built in. Its offline launch path does not verify game ownership. Please test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](https://github.com/ALLEN201123/QCL2/blob/main/docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 测试前请备份

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

建议先确认启动器能正常打开、内置 Java 8 可用、横屏下侧栏可滚动到底，再用存档副本检查读写与重启后恢复。32 位 x86 不含 Java 25。部分原生库尚未达到 16 KiB 页对齐；实际声音、帧率与多人联机仍需真机验证。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

签名证书 SHA-256（单个文件请对照上方校验表）：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)
