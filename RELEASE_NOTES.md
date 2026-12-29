# QCL 2 · Alpha 1.0.0 公开测试

**Quanta Craft Launcher 2** · Android 8.0+ · `com.qcl.launcher.v2` · versionCode 1 · 预发布版

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](https://github.com/ALLEN201123/QCL2/blob/main/README_EN.md)

## 安装前：登录与许可

App ID 申请已提交，尚未确认获批。**本版未内置获批的 Microsoft 客户端 ID，仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请将本次测试限于启动器本身，不要使用未验证身份进入游戏或访问服务器。

This build has no approved Microsoft client ID built in. Its offline launch path does not verify game ownership. Please test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](https://github.com/ALLEN201123/QCL2/blob/main/docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 选择一个 APK

| 设备 | 安装包 |
| :-- | :-- |
| 大多数安卓手机 | [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm64.apk) |
| 32 位 ARM 手机 | [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm.apk) |
| Intel 设备或模拟器 | [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86_64.apk) · [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86.apk) |
| 不确定架构 | [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-universal.apk) |

[SHA-256 校验和](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/SHA256SUMS.txt) · [对应版本源码](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-source.zip) · [开源许可](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/LICENSE) · [第三方说明](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/THIRD_PARTY_NOTICES.md)

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

## 建议测试

1. **首次运行**：选择共享目录或应用专属目录，检查内置 Java 环境和界面语言。32 位 x86 不含 Java 25。
2. **存档迁移**：从一代复制一个测试世界，核对源文件和已有同名世界不被覆盖。创建快照并按新名字恢复，确认原档仍在。
3. **旧版工具**：检查中文补丁和手动选档能否分别设置、重启后能否保留。文字匹配 174 个原始客户端指纹；选档覆盖 25 个 Classic 和 19 个 Indev，至 20100223，20100227 起不接管。[版本与恢复指南](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/docs/qcl2/中文补丁与手动选档.md)
4. **版本更新**：打开“工具 → 检查更新”，确认同版本不提示重装，并测试关闭启动检查。

部分原生库尚未达到 16 KiB 页对齐。真实登录、真机 GPU、联网安装和多人联机尚未完成验证。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

二代签名证书 SHA-256（不是单个 APK 的摘要）：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```
