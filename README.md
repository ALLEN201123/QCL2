# QCL 2 · Alpha 1.0.0

<img align="right" width="80" alt="QCL 2 临时图标" src="qcl2-preview.svg">

量子方块启动器的第二代 Android 客户端。它继承一代 QCL 的游戏启动链，重新设计手机横屏首页、首次安装和迁移工具。**Alpha 1.0.0 已开放测试**，可与一代并存。手机端暂用当前图标，正式图标待定。

**[下载公开测试版](https://github.com/ALLEN201123/QCL2/releases/tag/qcl2-alpha-1.0.0)** · [反馈问题](https://github.com/ALLEN201123/QCL2/issues/new?template=bug_report.md) · [变更说明](RELEASE_NOTES.md) · [构建](docs/qcl2/BUILD.md) · [English](README_EN.md)

| 手机首选 | 老款 32 位 ARM | 模拟器 / Intel | 不确定架构 |
| :--- | :--- | :--- | :--- |
| [ARM64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm64.apk) | [ARMv7](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-arm.apk) | [x86_64](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86_64.apk) / [x86](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-x86.apk) | [Universal](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/QCL2-Alpha-1.0.0-universal.apk) |

只需下载一个 APK。**先备份存档，再用副本测试。** 从旧的二代本地调试包迁移时，签名不同，不能直接覆盖；请勿为安装而贸然清除应用数据。Classic 旧档还依赖本次安装的私有登记。[安装前必读](RELEASE_NOTES.md) · [文件校验和](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.0/SHA256SUMS.txt)

![QCL 2 中文首页](docs/qcl2/launcher.png)

## 从哪里开始

- **Android 8.0 及以上**。一般 64 位安卓手机用 `arm64`；不确定架构用 `universal`。也提供 `arm`、`x86_64` 和 `x86`。所有包均使用同一个二代包名 `com.qcl.launcher.v2`，选一个即可。
- 初次打开时可选共享目录 `QCL2/.minecraft` 或应用专属目录。后者不用全部文件访问权限，但卸载会清除数据。安装包内有 Java 8、17、21、25；32 位 x86 不提供 Java 25。安装运行环境不需下载游戏文件。
- 进入首页选择**安装游戏**，或打开**从一代迁移**。有版本后可直接选版本、切换账户、启动。长按头像快速换号。工具中提供触屏与按键、Java、启动自检、存档快照、空间分析、下载任务、语言与更新。
- 语言可选跟随系统、English、简体中文或繁體中文。小屏隐藏部分导航文字；大字号保留可点的图标和完整操作入口。

| 首次启动 | 工具 |
| --- | --- |
| ![首次启动](docs/qcl2/first-run.png) | ![工具](docs/qcl2/tools.png) |

## 旧版世界与中文

**工具 → 旧版中文补丁**可选择简体中文、只显示中文字形或关闭。**工具 → 手动选档**独立开关。重新启动干净的原版客户端后，在游戏原来的“保存关卡 / 载入关卡”入口操作。选择已有存档需要二次确认，覆盖前自动保留历史备份。没有预先选择的存档。

| 另存为或选择覆盖 | 查看和载入旧备份 |
| --- | --- |
| ![保存世界](docs/qcl2/worlds-save.png) | ![历史备份](docs/qcl2/worlds-history.png) |

本次文字层匹配 174 个原始客户端指纹，手动选档支持 25 个 Classic 和 19 个 Indev（截至 **20100223**）。20100227 起不启用旧式选档。在内置游戏 JVM 启动时注入，不修改游戏 JAR 或替换游戏类。未知或已改过的原包不会靠相似文件名强行匹配。

[完整版本范围、存放位置和恢复方式](docs/qcl2/中文补丁与手动选档.md) · [运行时组件与复核](tools/qcl2zh/README.md)

## 从旧版带走什么

先退出正在运行的游戏并另存重要世界。选择旧版的 `.minecraft` 或它的父目录；默认查找共享存储下的 `QCL/.minecraft`。只勾选存档就能迁移，不需要搬整套客户端。点**检查文件**查看数量、大小和示例，确认后才复制；已有同名世界不会覆盖。版本隔离的存档若缺少对应版本，会移到公共存档区并附上原版本名。目标始终是二代默认库，和当前另选的自定义库分开。

游戏版本、依赖库、资源可选，模组等也需手动勾选。请只复制可信的版本和模组。不会导入启动器账户库、登录令牌、按键布局或渲染配置。写入会分项校验，取消保留已完成项，未完成项不对外显示。**工具 → 存档与快照**可以查看区块分布、创建快照、按新名字恢复副本；快照放在 `QCL2/snapshots`，不是卸载前的异机备份。

## 一代与 CE 的边界

鼠标、触屏、虚拟按键、JNI 桥、LWJGL 与渲染库均以 **QCL 1.7.6 正式版**为准。`tools/verify_input.py` 同时检查源码和 APK 内的受保护文件。没有引入 QCL-CE 的鼠标、输入或渲染实现。

感谢 WEEB123321 提议合并并维护 QCL-CE。只从可核对的 CE 源文件中选取小范围逻辑：例如仅在版本类型缺失时才按纯数字版本号补判，明确标记的快照仍是快照。区块分布、迁移与下载写入在二代独立实现。CE 压缩包不是完整源码，不能据此宣称已审核整个 CE。

## 更新与测试范围

- Microsoft 登录使用系统浏览器与设备代码。本包没有内置获批应用 ID。开发者可在 Alpha 登录入口填写自己的公共客户端 ID，或用 `QCL2_OAUTH_CLIENT_ID` 构建。入口不接收密码或客户端密钥。未完成真实账号验证。
- 在**工具 → 检查更新**中可手动检查或关闭启动时检查。二代只读取[本仓库的版本清单](docs/releases/qcl2_version.json)，不会推送一代版本；下载前由你选择，安装前核验包名、版本、长度、摘要与签名，最后由 Android 确认。[维护说明](docs/releases/README.md)
- 部分原生库尚未达到 16 KiB 页对齐；这类设备可能无法安装或启动。模拟器请优先选择对应架构的安装包。
- 截图来自 Android 14 离线界面测试。原版、Fabric、Quilt 安装测试使用模拟 HTTP 数据。没有在真机上验证 GPU、外接鼠标、多人联机或真实游戏帧率。

## 📜 开源协议

本项目采用 **[GNU GPL-3.0](LICENSE)** 授权。分发 APK 时须同时提供对应源码。

第三方组件与各自许可、署名见 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。

---

## 🤝 贡献与致谢

### 相关项目

- [HMCL](https://github.com/HMCL-dev/HMCL) / [HMCL-PE](https://github.com/Tungs-HMCL/HMCL-PE)：历史来源（1.1.0 及更早版本的代码基础）
- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) / [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android)：JVM 启动与 LWJGL 移植
- [Boat](https://github.com/AOF-Dev/Boat)：另一套启动后端与 lwjgl2 移植
- [FoldCraftLauncher (FCL)](https://github.com/FCL-Team/FoldCraftLauncher)：1.1.1 起启动 / 渲染 / 输入 / 运行时方案的参照
- [Terracotta](https://github.com/burningtnt/Terracotta) + [EasyTier](https://github.com/EasyTier/EasyTier)：多人联机与组网
- [GL4ES](https://github.com/ptitSeb/gl4es) / [NG-GL4ES](https://github.com/ShirosakiMio/NG-GL4ES)：OpenGL → GLES 转换层
- [authlib-injector](https://github.com/yushijinhun/authlib-injector)：第三方认证
- [BMCLAPI](https://bmclapi2.bangbang93.com/)：国内下载镜像

### 特别感谢 WEEB123321

QCL 能从 HMCL-PE 里独立出来，WEEB123321 是最初提出这件事的人。他也给过实打实的反馈（CI 修复、Zip Slip、PatchMerger 比较器写错等），并维护经授权的社区派生版 QCL-CE，在此一并致谢。

---

## ⚠️ 免责声明

- QCL 是独立第三方项目，与 Mojang Studios、Microsoft 没有关联、背书或官方授权。
- 多人联机功能（Terracotta）仅限中国大陆地区使用。
