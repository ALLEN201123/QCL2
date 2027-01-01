# QCL 2 · 量子方块启动器

<img align="right" width="76" alt="QCL 2 临时图标" src="qcl2-preview.svg">

**Quanta Craft Launcher 2** 是面向 Minecraft: Java Edition 的开源 Android 启动器。你可以在手机上管理 Java 环境、迁移一代存档、为旧版世界保留多份备份。

[English](README_EN.md) · [版本说明](RELEASE_NOTES.md) · [账户与数据](docs/qcl2/ACCOUNT_ACCESS.md) · [构建与测试](docs/qcl2/BUILD.md)

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> QCL 2 由 [ALLEN201123](https://github.com/ALLEN201123) 独立维护、发布并负责。需要帮助请[提交项目工单](https://github.com/ALLEN201123/QCL2/issues/new/choose)。

## [Alpha 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · 公开测试版 · `versionCode 6`

**Android 7 请选择 32 位 ARM 或 x86 包，不要下载通用包。** Android 8 及以上的大多数手机可选 ARM64。先备份存档，再用与原安装包相同架构和签名的 APK 覆盖安装。

| 设备 | 安装包 | 最低 Android |
| :-- | :-- | :-- |
| 大多数安卓手机 | [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-arm64.apk) | 8.0+ |
| 32 位 ARM 手机 | [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-arm.apk) | 7.0+ |
| 32 位 Intel 设备或模拟器 | [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-x86.apk) | 7.0+ |
| 64 位 Intel 设备或模拟器 | [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-x86_64.apk) | 8.0+ |
| 不确定架构 | [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-universal.apk) | 8.0+ |

[源码 ZIP](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/QCL2-Alpha-1.0.5-source.zip) · [SHA-256 校验表](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.5/SHA256SUMS.txt) · [安装须知与签名指纹](RELEASE_NOTES.md) · [报告问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md)

已安装二代？打开 **工具 → 检查更新**。如果没有收到提示，也可以从上表手动下载。Android 会在安装前请求确认。

### 本版修复

**x86 上 Java 8 停在 7/8？** 先备份存档，用同签名的 1.0.5 x86 包覆盖安装。若出现「重试」或「安装组件」，点一次，等候进入首页。不必清数据或卸载。遇到其他错误，请保留错误摘要和版本号。

- Android 7：修复账户列表初始化崩溃，以及准备输入时因缺少 Android 8 鼠标捕获接口而退出的问题。7.x 不提供系统级指针锁定。
- 远古版：仅在确认客户端逐字节相同的四对 PC/RD 版本中合并显示，两个名字都能搜索。为 7.x 的两个归档域名单独补充证书链支持。
- 中文补丁、字库、存档与声音注入沿用 1.0.4。无需单独安装文字资源。

在 x86 模拟器上，Android 7.0 从 1.0.4 覆盖升级、Android 7.1.1 全新安装均能进入首页。两台模拟器都通过冷启动和账户页三轮开关测试。

### 登录与许可

**Microsoft 登录：** 维护者已收到 QCL 2 App ID 加入 Minecraft API 允许列表的通知。这不代表官方认可本项目。上表中的签名包已配置二代客户端 ID，玩家无需填写，源码不包含该值。真实账户登录尚待验证。离线启动仍有未验证游戏所有权的路径，**本地账户不是游戏许可**。

启动器不含游戏客户端，也不授予游戏许可。游玩须持有有效的 Java 版许可并完成身份与所有权验证。请使用获授权的游戏来源。参见[账户说明](docs/qcl2/ACCOUNT_ACCESS.md)、[Minecraft EULA](https://www.minecraft.net/en-us/eula) 和[使用指南](https://www.minecraft.net/en-us/usage-guidelines)。

### 版本与安装说明

**[全部版本（含预发布）](https://github.com/ALLEN201123/QCL2/releases)** · [Alpha 1.0.5](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.5) · [Alpha 1.0.4](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.4) · [Alpha 1.0.3](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.3) · [Alpha 1.0.2](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.2) · [Alpha 1.0.1](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.1) · [Alpha 1.0.0](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)

测试版在 GitHub 标记为 **Pre-release**。只看正式版的入口可能为空，请用上方链接查看。

32 位 ARM 手机选 **arm（armeabi-v7a）**，32 位 Intel 设备或模拟器选 **x86**。这两个独立包最低 Android 7.0（API 24），在 Android 7.x 使用 Holy GL4ES。**arm64、x86_64 和 universal** 仍需 Android 8.0（API 26）。实际能运行的游戏还取决于 Java、内存和 GPU。

**先备份，再测试。** 旧调试包与公开版的签名不同。不要为覆盖安装而删除应用数据：卸载会清除应用专属目录和 Classic 存档登记，单独保留 `.mine` 文件不能恢复登记。

「设置」左上角的液态玻璃开关默认关闭。「设置 → 关于 → 全部版本」可以找到历史预发布版。

## 从一代迁移

> 下方截图为早期测试版的操作示例，界面以本版为准。

| 选择要复制的内容 | 管理存档与运行环境 |
| :-- | :-- |
| ![默认只选存档，先检查文件](docs/qcl2/migration.png) | ![QCL 2 工具面板](docs/qcl2/tools.png) |

1. 首次启动可选共享目录 `QCL2/.minecraft`，也可选不需要全部文件访问权限的应用专属目录。内置 Java 8、17、21、25；32 位 x86 不含 Java 25。
2. 退出游戏，另存重要世界。打开**工具 → 从一代迁移**，选择旧版的 `.minecraft` 或其父目录。默认只选存档。点**检查文件**核对数量和大小，再确认复制。
3. 已有同名世界不会被覆盖。找不到对应版本的隔离存档会复制到公共存档区，名称中保留原版本。目标始终是二代默认库；取消后保留已完成项。启动器账户、登录令牌、按键布局和渲染配置不会导入。
4. **工具 → 存档与快照**可查看区块分布、创建快照，并按新名称恢复副本。`QCL2/snapshots` 是本地目录，不能代替异机备份。

## 旧版中文与手动选档

| 另存为或选择覆盖 | 从历史备份载入 |
| :-- | :-- |
| ![手动保存世界](docs/qcl2/worlds-save.png) | ![历史备份列表](docs/qcl2/worlds-history.png) |

- **旧版中文补丁**：简体中文、仅中文字形、关闭。按指纹识别 174 个原始客户端，启动时加载，不改写游戏 JAR，也不替换游戏类。
- **手动选档**：独立开关，覆盖 25 个 Classic 和 19 个 Indev 客户端，截至 **20100223**。20100227 起不接管原菜单。覆盖存档前需确认，并保留旧副本。

[版本范围与恢复指南](docs/qcl2/中文补丁与手动选档.md) · [运行时组件](tools/qcl2zh/README.md) · [首次启动](docs/qcl2/first-run.png) · [中文首页样例（未登录）](docs/qcl2/launcher.png)

## 更新与测试范围

- **工具 → 检查更新**可手动检查或关闭启动检查。二代只读取[本仓库的版本清单](docs/releases/qcl2_version.json)，安装前核对包名、版本、大小、摘要和签名，再由 Android 请求确认。[发布与升级](docs/releases/README.md)
- 支持简体中文、繁體中文、English 和跟随系统。截图来自 Android 14 的界面测试；原版、Fabric、Quilt 的安装测试使用模拟响应。截图和模拟测试不代表真实账号登录或真机游戏验证。
- 部分原生库尚未达到 16 KiB 页对齐。真机 GPU、外接鼠标和多人联机尚需验证。Terracotta 多人联机功能仅限中国大陆地区使用。
- 工单公开可见。请先遮盖联系方式、账号、设备码、令牌、私人路径和服务器地址，勿上传完整日志、设置文件或存档。

## 源码与许可

鼠标、触屏、虚拟按键、JNI、LWJGL 与渲染库沿用 **QCL 1.7.6 正式版**，没有移植 QCL-CE 的输入或渲染。Android 7 的鼠标兼容分支、输入框和 x86 解包工具单独固定摘要。仅在版本类型缺失时参考 CE 的纯数字版本号判断；明确标记的快照仍按快照处理。[输入校验工具](tools/verify_input.py)

启动器代码采用 [GNU GPL-3.0](LICENSE)。分发 APK 时须提供对应源码；游戏及第三方资源不因本项目开源而获得额外授权。参见[第三方组件与许可](THIRD_PARTY_NOTICES.md)。

### 相关项目

- [HMCL](https://github.com/HMCL-dev/HMCL) / [HMCL-PE](https://github.com/Tungs-HMCL/HMCL-PE)：历史来源（1.1.0 及更早版本的代码基础）
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) / [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android)：JVM 启动与 LWJGL 移植
- [Boat](https://github.com/AOF-Dev/Boat)：另一套启动后端与 lwjgl2 移植
- [FoldCraftLauncher (FCL)](https://github.com/FCL-Team/FoldCraftLauncher)：1.1.1 起启动 / 渲染 / 输入 / 运行时方案的参照
- [Terracotta](https://github.com/burningtnt/Terracotta) + [EasyTier](https://github.com/EasyTier/EasyTier)：多人联机与组网
- [GL4ES](https://github.com/ptitSeb/gl4es) / [NG-GL4ES](https://github.com/ShirosakiMio/NG-GL4ES)：OpenGL → GLES 转换层
- [authlib-injector](https://github.com/yushijinhun/authlib-injector)：第三方认证
- [BMCLAPI](https://bmclapi2.bangbang93.com/)：国内下载镜像
