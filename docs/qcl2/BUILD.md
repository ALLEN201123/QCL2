# QCL 2 · 开发与复核

## 版本与隔离

| 项 | 值 |
| --- | --- |
| 应用名 / 版本 | QCL 2 / Alpha 1.0.8（versionCode 9） |
| Android 安装包名 | `com.qcl.launcher.v2` |
| Java / JNI 命名空间 | `com.qcl.launcher`，保留一代 JNI 绑定 |
| 最低 / 目标 API | arm（armeabi-v7a）和 x86 独立包 24 / 34；arm64、x86_64、all 为 26 / 34 |
| 上一版 1.0.6 源码 | [5a1b23e21615](https://github.com/ALLEN201123/QCL2/tree/qcl2-alpha-1.0.6) · [源码 ZIP](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.6/QCL2-Alpha-1.0.6-source.zip) · [SHA-256](https://github.com/ALLEN201123/QCL2/releases/download/qcl2-alpha-1.0.6/SHA256SUMS.txt) |
| 初始源码基线 | `0582c674432d29cb70467cdec49b5ab2cdc05cef` |
| 输入与渲染基线 | QCL 1.7.6 · `6f9dbdc4ad808afae0e7b3fc9d396cb54af776d1` |
| CE 资料 | `f02b4350cbb2e5c6df4295f07e2a61ae1140dc9a` 的本地索引和可读取对象，非完整检出 |

一代工作树只读。二代游戏默认目录为共享存储的 `QCL2/.minecraft`，或应用专属目录下的同名子目录。没有复用一代的签名、更新清单或 OAuth 注册。公开测试版使用独立的二代签名；请勿把测试机的调试包当成发布包。

## 常规源码构建 / Build from source

JDK 17、Gradle 7.5.1（项目 wrapper，固定 SHA-256）、Android SDK Platform 34、Build Tools 34.0.0、NDK 27.3.13750724。Windows 建议把源码解压至较短的英文目录，设置好本机 `JAVA_HOME` 和 `ANDROID_HOME`。在解压后的项目根目录执行：

```powershell
.\gradlew.bat --no-daemon -Darch=arm64 :QCL:assembleRelease
```

32 位 ARM 用 `-Darch=arm`，32 位 x86 用 `-Darch=x86`，两个独立包都采用 AGP 7.4.2 和 `desugar_jdk_libs_nio:2.0.3`，给 Android 7 补齐常用 NIO 路径和时间 API。仅此两个变体共用历史路径下的 `src/x86Nougat/AndroidManifest.xml`。其中 SimpleFPEWrapper 是无组件的纯原生可选层，Android 7 强制使用自带 FPE 的 Holy GL4ES，不启用该可选层；Android 8 及以上保留原选择。其他变体继续用 AGP 7.2.2。更换架构请用独立构建目录或先清理上一个构建的输出，避免打包残留。

在 Linux 使用 `sh ./gradlew --no-daemon -Darch=arm64 :QCL:assembleRelease`。架构参数可选 `arm64`、`arm`、`x86_64`、`x86`、`all`；最后一个产物标为 `universal`。APK 在 `QCL/build_alt/outputs/apk/release/`。运行库已在源码内；首次构建仍可能需要下载 Gradle 依赖。未提供签名材料时，本地 Alpha 构建默认使用开发机的调试证书，与公开 APK 不同。`-Pqcl2Unsigned=true` 输出未签名包，供独立签名流程使用。正式包请按[发布检查表](../releases/README.md)复核。

**公开测试版构建。** 本次发布的 APK 在独立工作目录中从本版源码构建，输入和渲染基线为 QCL 1.7.6 正式包，另有下列三项摘要覆盖。已编译的原生库逐文件核对后再打包，Gradle 输出未签名包，最后由二代专用密钥签名。普通 NDK 重建的 GNU Build ID 可能不同，开发机也没有公开版的私钥，因此不能直接比较整包哈希来判断重建结果。

32 位独立包使用 AGP 7.4.2，其他包沿用 AGP 7.2.2，均使用 Kotlin 1.8.22。旧版 lint 在处理新 Kotlin 元数据时会输出版本不匹配，且会提示 compileSdk 34 超出旧插件的测试范围。构建退出码、APK 签名、资源及运行时测试另有记录，这些结果不等于消除了 lint 兼容性问题。

## 无网络复核 / Offline verification

Python 3.9+、JDK 17。`check_alpha.py` 优先使用 Gradle 缓存中本项目已使用的 Gson 2.10.1，也可以显式传入 `--gson 文件路径`。无需模拟器、真实账户或网络。示例中把 APK 路径替换为实际文件：

```powershell
python -B -X utf8 tools/verify_input.py
python -B -X utf8 tools/renderer/verify_gl4es.py
python -B -X utf8 tools/check_alpha.py
python -B -X utf8 tools/check_alpha.py ..\QCL2-Alpha-1.0.8-arm.apk
```

- `verify_input.py` 核对输入与渲染锁中的 530 个文件以及 5 个仅作路径或品牌调整的适配文件。提供 APK 时还核对相应 ABI 的原生库、Java、LWJGL、触控资源与注入组件。锁文件为 `tools/input-1.7.6.json`。
- `check_alpha.py` 运行存档迁移、版本清单、更新选择、模拟登录、运行环境检查及下载测试。传入本次交付 APK 时，还会用应用自己的更新验证器离线流式核对包的大小和 SHA-256。输入应是原文件名的本次产物，自行重新签名的 APK 不应通过这一步。
- 本机另执行 Robolectric Android 14 界面和安装测试。一代原生输入桥用宿主 JNI 测试桩回放；运行库测试在 Windows 上用 JDK 8 unpack200 解包并检查链接目标。没有把这些结果当作实体手机上的 ELF、鼠标或 GPU 运行结果。`home-en.png` 中的版本与账户为测试数据，`launcher.png` 为无账户的首页。

## 旧版文字与手动选档

- [玩家指南](中文补丁与手动选档.md) 与 [JVMTI 入口和编译方式](../../tools/qcl2zh/README.md)。四个 ABI 的桥和 Java 8 资源已随源码提供，Gradle 不会另行下载或修改旧游戏包。
- `python -B -X utf8 tools/check_alpha.py --classic-only` 检查 174 个文字配置、25 个 Classic 和 19 个 Indev 的合成存档，包含 830 项断言、人类动作计时和 756 组组件加载测试。路径测试要求临时目录使用不含空格的 ASCII 路径；必要时将 `TEMP`（或 `TMPDIR`）指向这样的空目录。
- 复核内置组件：`python -B -X utf8 tools/qcl2zh/build.py --check`。需先设置 JAVA_HOME 和 ANDROID_NDK_HOME，或显式传入 --java 及 --ndk。该步骤只在临时目录重建并比对，不会重写现有组件。
- 真实客户端样本不随项目分发。离线跨进程回归从原版暂停菜单的按钮回调进入选档页，使用原版选档绘制入口和地图读写器，桌面 JVM 与 Android 14 Robolectric 面板通信；显示切换和进度绘制由测试桩接收。不能据此宣称手机 GPU 或整场游戏已经实测。

## 登录与更新

- Microsoft 登录采用应用内微软授权页，系统浏览器可选。使用 [设备代码流程](https://learn.microsoft.com/zh-cn/entra/identity-platform/v2-oauth2-device-code)。维护者已收到 QCL 2 App ID 加入允许列表的通知；真实登录与游戏许可仍需单独验证。详见[账户与数据](ACCOUNT_ACCESS.md)。
- 源码不包含维护者的客户端 ID。只有受信任的构建进程才从环境变量 `QCL2_OAUTH_CLIENT_ID` 读取本项目的公开客户端 ID，Gradle 将其写入 `string/oauth_api_key`。请勿在源码、命令行或日志中写出实际值，不给外部 PR 传入发布变量。缺少此变量的 Alpha 保留开发者测试入口；分支项目请注册并申请自己的 ID。
- 分发 APK 即意味着其中的[公开标识符](https://www.rfc-editor.org/rfc/rfc6749#section-2.2)可被读取。构建注入不等于加密。设备码、令牌、账户密码和客户端密钥均不得写入源码、构建日志或安装包。发布前核对签名和应用 ID 的匹配结果，不打印其值。
- 获得客户端 ID、通过格式校验、模拟登录和验证玩家拥有游戏是不同的事。准备发布时，应对每个启动及联网入口分别测试无账号、无许可、会话失效、拒绝授权、账户切换和验证服务不可用，确保这些情况不能降级为未验证的游戏访问。
- [二代版本清单](https://github.com/ALLEN201123/QCL2/blob/main/docs/releases/qcl2_version.json)保留给兼容客户端；1.0.8 还会查询 GitHub Releases 的最近五条发布。`tools/qcl2_version.example.json` 只用于核对本次五种架构的安装包。发布源码或更新快照都不会修改线上的更新清单。
- 图标是独立的矢量暂定稿，见 `qcl2-preview.svg`。更换正式标识时须同步普通、自适应和单色图层，不要改动游戏触控实现。

## 界面回归

- 设置首页左上角为液态玻璃开关，下方列表独立滚动。在浅色与深色主题中测试开关、整行点击、切换分类和冷启动恢复。旧设置不含该字段时应当关闭。关闭后原有背景仍可用。
- 测试 480 × 270 dp 横屏、放大字体和 800 × 360 dp 横屏。滚到联机左栏最后一项，横向滚动下载和版本管理标签，切换账户页，查看启动检查，并测试无网络时的版本列表。
- 设置的「关于」与工具面板均可直达 [GitHub 全部版本](https://github.com/ALLEN201123/QCL2/releases)，包括预发布。网页入口与应用内检查相互独立。

## 安装验证边界

在同一个新库中用小型测试文件验证原版、Fabric 与 Quilt 的下载、校验、合并、写入和版本识别；模拟镜像失败以及校验不通过。未下载或随包提供游戏客户端。Forge、NeoForge 等沿用一代路径，仍需分别联调。首次真实设备验收应依次检查安装、冷启动、权限选择、存档副本、空库与已有版本、游戏首帧、鼠标锁定/释放、按键焦点、触控多指、恢复前后台和不同渲染器。

## Alpha 1.0.4 渲染器与动作

[渲染器检查与真机复核](../../tools/renderer/)包含可选的 CPU 回归。原始库 SHA-256 锁保持不变。[动作模块](../../tools/qcl2zh/README.md)只在识别到对应客户端时调整相位。五包更新选择与校验使用 tools/qcl2_version.example.json 做离线测试，不能据此判断线上已推送。

## Alpha 1.0.5：Android 7 与文字资源

- `tools/input-1.7.6.json` 不变。`tools/verify_input.py` 单独核对 MKManager、TouchCharInput 和 x86 解包工具的原始与新摘要。`tools/verify_runtime.py` 检查 ELF 结构、架构和可执行入口。切勿将 7/8 故障改为直接通过校验。
- 32 位 ARM 和 x86 共用 `src/x86Nougat/res`。自带的两份 ISRG 证书只补给两个归档主机，子域名不继承。Android 8+ 使用原有系统策略。7.x 不依赖 `View.OnCapturedPointerListener`，不会得到无限相对移动。
- 在 1.0.5 中这四项功能共用一个 Java 桥。复核旧包请使用该版本的源码和原校验表。
- 在已备份的测试机上从 1.0.3 或 1.0.4 更新：确认 Java 8 准备完成、能连续两次进入首页、账户列表正常显示。先用不含个人数据的设备验证，模拟器和离线测试不能代替物理 GPU、鼠标及游戏测试。

## Alpha 1.0.6：独立加载及回归

- 四种功能使用独立的 Java 8 包：`bridge-text.jar`、`bridge-saves.jar`、`bridge-audio.jar` 和 `bridge-motion.jar`。文字包仍含词典和字模。只开选档或仅声音包校验失败时，不能让声音成为选档的前置条件。
- `AgentFiles.prepare` 返回实际可用的组件。`DomainRoutes` 用四种 ABI 检查组合、损坏、缺失、已校验缓存及 28 个保护条件。它不启动游戏 JVM，也不替代设备测试。
- 字节级构建使用 JDK 17、NDK 27.3.13750724，打包时用 CPython 3.12.10、zlib 1.3.1。其他压缩器可能生成内容相同但摘要不同的 JAR。不要为了通过校验而改摘要表；先比对内部条目和工具链。
- 建议回归：用存档副本在 `c0.24_st_03` 和 `in-20100223` 只开选档，保存、退出、重启后再载入；关闭选档应恢复原行为。检查 `20100227` 未被接管。

## Alpha 1.0.7：渲染器选择与更新入口

- [渲染器复测说明](../../tools/renderer/README.md)包括长按启动、版本和全局三条路径。用独立测试目录模拟旧的空值、只读、并发更改、缺少库和自定义版本名，确认失败时没有改写配置。Android 7 保留 Holy-GL4ES 限制。
- 手动检查时区分「当前已安装」「清单尚未收录」「没有更高版本」与网络错误。首个入口即使返回 HTTP 200，也可能仍是旧清单；无有效升级时重试备用入口。旧客户端不具备此修正。
- 源码 ZIP 内的 `tools/qcl2_version.example.json` 是离线测试样本，不是线上配置。解压后可运行 `python -B tools/qcl2_release.py check --file tools/qcl2_version.example.json`。旧客户端读取单独维护的主分支索引，构建 APK 或上传预发布附件不会切换该索引。

## Alpha 1.0.8：历史存档、配色、开服、登录与 Starling

- `tools/check_alpha.py` 使用合成存档、离线传输和模拟授权响应。覆盖 44 个可选档客户端、当前与历史的错误选择、同名保护、两套配色、重试、域名限制、服务器配置和资源包复制。不会在电脑上启动游戏。未指定 APK 时只验证测试清单；传入五种签名包可逐个流式校验。
- 运行 Android 版时另测冷启动、升级保留、切换日夜和返回前台后的账户名与输入框、授权页首次绘制与返回、服务器目录重扫和首次启动确认。不要在工单附设备码、账户文件或完整崩溃日志。
- [Starling](STARLING.md) 是独立安装包。没有绑定第三方账户或游戏进程的私有接口。用自建资源包测试系统文档导入、重名拒绝、签名匹配、启动入口和诊断，不能用“下载成功”代替“进入世界”验收。
- 更新检测先读取发布数据，再兼容旧清单。发布正文须保留唯一的应用包名与版本代码行，规则见[发布说明](../releases/README.md)。
