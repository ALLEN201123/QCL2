# QCL 2 · Alpha 1.0.0 公开测试

Android 8.0+ · `com.qcl.launcher.v2` · versionCode 1 · **预发布，不是稳定版**。本次保留临时图标，不替代一代。

## 下载安装

| 设备 | 安装包 |
| --- | --- |
| 大多数新款安卓手机 | [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm64.apk) |
| 32 位 ARM 手机 | [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm.apk) |
| 64 位 / 32 位 Intel 设备或模拟器 | [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86_64.apk) / [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86.apk) |
| 不确定设备架构 | [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-universal.apk) |

只装一个 APK，模拟器优先选匹配架构。首次打开可选共享的 `QCL2/.minecraft` 或应用专属目录。安装包内置 Java 运行环境，不含游戏客户端。

**先备份再测试。** 可与一代共存。选择“从一代迁移”前先退出游戏，只用存档副本。旧的二代本地调试包与公开版签名不同，不能直接覆盖安装。卸载会清除应用内数据及专属目录，Classic 存档登记也会丢失；仅复制 `.mine` 文件不能恢复登记。不要为了试用而删除仅有的存档。

## 这次重点测什么

1. 从空库启动，或从一代复制一个世界，确认原目录和已有同名世界没有被覆盖。
2. 在**工具**里独立设置旧版中文补丁和手动选档。用干净的 `in-20100223` 另存两个世界，按名称载入、取消覆盖、确认覆盖、再从历史副本载入，退出重开后复查。可另测 `c0.24_st_03`。文字匹配 174 个原始客户端指纹；手动选档覆盖 25 个 Classic 和 19 个 Indev，20100227 起不接管。[版本与恢复指南](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/docs/qcl2/中文补丁与手动选档.md)
3. 试按键、触控、鼠标锁定与释放、切后台再恢复、长按启动按钮切换渲染器。沿用 QCL 1.7.6 的输入和渲染，不移植 CE 对应模块。
4. **工具 → 检查更新**可手动检查或关闭启动检查。同版本不会提示重装；下次升级仍须用户确认。

## 限制与反馈

- 本版未内置获批的 Microsoft 公共应用 ID。普通测试可先用本地账号。不要把密码、验证码或令牌发到 Issues。
- 32 位 x86 不含 Java 25。部分原生库不满足 16 KiB 页对齐。真实手机的 GPU、设备登录、联网下载和多人游戏仍需实测。
- [反馈问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md)：附机型、Android 版本、所用 APK 架构、游戏版本、Java、渲染器、复现步骤及脱敏日志片段。

[版本源码](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-source.zip) · [SHA-256 校验和](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/SHA256SUMS.txt) · [开源许可](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/LICENSE) · [第三方说明](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/THIRD_PARTY_NOTICES.md)

二代签名证书 SHA-256（**不是 APK 摘要**）：`2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b`
