# QCL 2 · Alpha 1.0.3 候选版

**versionCode 4**。这次扩展的是 32 位 ARM 的安装与启动兼容性，不是修改旧版本的发布附件。

| APK 后缀 | Android 最低版本 | 适用架构 |
| --- | --- | --- |
| arm | 7.0 / API 24 | 32 位 ARM，armeabi-v7a |
| x86 | 7.0 / API 24 | 32 位 Intel |
| arm64、x86_64、universal | 8.0 / API 26 | 两个 64 位包和通用包 |

Android 7.x 使用 Holy GL4ES。Java NIO 和时间 API 使用兼容库；旧版中文代理的 ARMv7 构建目标同步下调到 API 24。不能据此承诺每台设备都能运行所有游戏版本。

**English** · The 32-bit arm and x86 standalone APKs now target API 24. The other three APKs remain at API 26. The historical download links below still point to Alpha 1.0.2.

---

# QCL 2 · Alpha 1.0.2 公开测试（原版下载）

**Quanta Craft Launcher 2** · Android 8.0+（仅 32 位 x86 独立包 Android 7.0+） · `com.qcl.launcher.v2` · versionCode 3 · 预发布版

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
>
> 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责 · [联系维护者（公开工单）](https://github.com/ALLEN201123/QCL2/issues/new/choose) · [English](https://github.com/ALLEN201123/QCL2/blob/main/README_EN.md)

## 这次改了什么

- 设置左上角新增固定的**液态玻璃开关**，默认关闭。可点击整行，切换后即时更新；分类列表独立滚动，外观页显示效果和状态。仅使用壁纸小样，不截取游戏、网页或输入内容。
- 翻新首页与导航、启动和运行环境、版本与目录、下载中心和任务、安装、账户、联机、服务器、实验室、设置与常用弹窗。横屏可滚动查看长标签或侧栏，列表与输入框适配深浅色。
- 设置 → 关于、工具面板可直达 [全部版本（含测试版）](https://github.com/ALLEN201123/QCL2/releases)。GitHub 的正式版入口不包含预发布，这是另一条路径。

## 沿用 Alpha 1.0.1 的兼容性修复

- 修正旧资源索引、游戏实例的 resources 映射和 1.6.x 的资源目录。已识别的早期客户端可从本地注册声音；修复特定 Indev 音乐池缺项反复抛空指针。未把游戏音频放进 APK。
- 重做启动检查面板，显示版本、检查进度、下载速度及失败项。改进暗色文字和面板颜色，联机左栏可独立滚动到底部。
- 仅 32 位 x86 单架构包把最低系统下调至 Android 7.0。
- 建议用存档副本测试，先听按钮和脚步声，再对比进世界前后的日志。[复测说明](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.2/docs/qcl2/旧版声音和启动检查.md)

**English** · The home screen, launch checks, instances, downloads, installation, accounts, multiplayer, tools and settings have a new layout. **Liquid glass** is pinned at the top left of **Settings** and is off by default. Tap the row or the switch to change it. The categories scroll independently. **Settings → About → All releases** includes prereleases. Only the 32-bit x86 build supports Android 7.0 and 7.1. Back up your saves before testing.

## 安装前：登录与许可

App ID 申请已提交，尚未确认获批。**本版未内置获批的 Microsoft 客户端 ID，仍有未验证游戏所有权的离线启动路径。** 本地账户不等于游戏许可。请将本次测试限于启动器本身，不要使用未验证身份进入游戏或访问服务器。

This build has no approved Microsoft client ID built in. Its offline launch path does not verify game ownership. Please test launcher features only.

安装包包含 Java 运行环境，不含游戏客户端。游玩需要有效的 Java 版许可、身份验证和所有权验证。仅从获授权的来源获取游戏文件。[账户与数据说明](https://github.com/ALLEN201123/QCL2/blob/main/docs/qcl2/ACCOUNT_ACCESS.md) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [使用指南](https://www.minecraft.net/en-us/usage-guidelines)

## 选择一个 APK

| 设备 | 安装包 | 最低 Android |
| :-- | :-- | :-- |
| 大多数安卓手机 | [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/QCL2-Alpha-1.0.2-arm64.apk) | 8.0+ |
| 32 位 ARM 手机 | [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/QCL2-Alpha-1.0.2-arm.apk) | 8.0+ |
| 32 位 Intel 设备或模拟器 | [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/QCL2-Alpha-1.0.2-x86.apk) | 7.0+ |
| 64 位 Intel 设备或模拟器 | [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/QCL2-Alpha-1.0.2-x86_64.apk) | 8.0+ |
| 不确定架构 | [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/QCL2-Alpha-1.0.2-universal.apk) | 8.0+ |

[源码 ZIP](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/QCL2-Alpha-1.0.2-source.zip) · [SHA-256 校验表](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.2/SHA256SUMS.txt) · [对比上一版](https://github.com/ALLEN201123/QCL2/compare/qcl2-alpha-1.0.1...qcl2-alpha-1.0.2)

**先备份存档，再用副本测试。** 本版可与一代共存。旧的二代本地调试包签名不同，不能直接覆盖。卸载会清除应用数据、专属目录和 Classic 存档登记；只保留 `.mine` 文件不能恢复登记。

## 建议测试

先在没有存档的独立目录检查首页、下载列表和启动面板。打开液态玻璃，切到另一个页面再返回，重启启动器后确认仍保持开启，再关回普通模式。浅色、深色、大字体及小屏分别确认触控和文字。

1. **首次运行**：选择共享目录或应用专属目录，检查内置 Java 环境和界面语言。32 位 x86 不含 Java 25。
2. **存档迁移**：从一代复制一个测试世界，核对源文件和已有同名世界不被覆盖。创建快照并按新名字恢复，确认原档仍在。
3. **旧版工具**：检查中文补丁和手动选档能否分别设置、重启后能否保留。文字匹配 174 个原始客户端指纹；选档覆盖 25 个 Classic 和 19 个 Indev，至 20100223，20100227 起不接管。[版本与恢复指南](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.2/docs/qcl2/中文补丁与手动选档.md)
4. **版本更新**：打开“工具 → 检查更新”，只应提示版本号更高且兼容的更新，不应提示重装当前版本。

部分原生库尚未达到 16 KiB 页对齐。真实登录、真机 GPU、联网安装和多人联机尚未完成验证。旧版声音与帧率还需真机复测。

[报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) 时请注明机型、Android 版本、APK 架构和复现步骤。工单公开可见，切勿附上邮箱、密码、设备码、令牌、账号文件、完整日志或私人存档。

二代签名证书 SHA-256（不是单个 APK 的摘要）：

```text
2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b
```

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)
