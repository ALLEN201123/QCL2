# Starling · Rust / Android

[QCL 2](../../README.md) · [English](../../README_EN.md) · [Starling upstream](https://github.com/starling-client/starling) · [中文本地化](https://github.com/kuangxing6367/starling-zh-cn)

**这是独立应用入口，不是 Java 版的渲染器。** QCL 2 不附带 Starling、游戏资产或外部账户。请使用自己有权使用的游戏文件，先备份原目录。Starling 的存档与 QCL 的 Java 版库分开。

## 手机操作

1. 在首页或 **工具 → Starling · Rust** 打开面板。选择渠道，查看版本、目标架构和 Vulkan 提示。QCL 的两个 Android 7 安装包仍能运行启动器；这里的 Starling 安装包要求 Android 8.0 以上。
2. 点 **下载安装包**。核对来源、大小和摘要。QCL 会检查完整性、签名、包名和原生库架构；没有通过时不会交给安装器。Android 可能要求允许此来源安装；确认后返回面板，再用系统安装器完成安装，不会静默安装。
3. 安装好后选择启动。首次设置、游戏文件、登录和玩法均由 Starling 自己处理。QCL 的登录不会传过去。若启动停滞，先从面板打开诊断；在模拟器上优先用与本机架构一致的上游包。
4. 选择 **导入文件**，通过系统选择器指定一个可信文档。打开或分享会把一次读取权限交给所选应用，接收不等于导入成功。资源包还可以选 **复制 ZIP 到资源包目录**，在系统选择器中指定 Starling 的 `resourcepacks` 文件夹。ZIP 上限 512 MiB，根目录须含 `pack.mcmeta` 和 `assets/`。不解包，不覆盖同名文件。复制后重新读取校验。该操作不能代替首次游戏设置。

| 渠道 | 目标 | 版本查询 |
| :-- | :-- | :-- |
| 中文正式版 | ARM64 | [正式清单](https://starling.wenrongxx.top/version.json) · [Releases](https://github.com/wenrongxx/starling-zh-cn/releases) |
| 中文测试版 | ARM64，独立包名 | [测试清单](https://starling.wenrongxx.top/beta.json) · [Releases](https://github.com/wenrongxx/starling-zh-cn-beta/releases) |
| 上游原版 | ARM64、ARM、x86_64、x86 | [上游发布](https://github.com/starling-client/starling/releases) |

## 接口边界

- 所给[中文仓库快照](https://github.com/kuangxing6367/starling-zh-cn/tree/b42bc3ac75f8d1c836b563c5b29ab672f48478ca)提供本地化代码和材料，不是可嵌入的游戏 SDK。翻译函数不是 Android 启动 API。QCL 不复制该项目的翻译表。
- 版本检查使用上述清单和 GitHub 发布元数据。离线参考包含固定版本的摘要和链接，不包含安装包。临时网络错误不应妨碍打开已安装、签名可信的客户端。新签名需独立复核。
- [公开 Android 接口](https://github.com/starling-client/starling/blob/v0.9.4/packaging/android/AndroidManifest.xml)：通过启动别名打开，支持单文档 VIEW / SEND、诊断和系统文档提供程序。不读其他应用私有目录，不注入游戏进程，不交换令牌。
- 模拟器验证覆盖下载、系统安装、进入上游首次设置、诊断和合成 ZIP 文件复制。能打开设置界面不代表已经进入世界。具体游戏资源、渲染和帧率需在目标设备上验证。

## Quick start

Open **Home or Tools → Starling · Rust**. Pick a channel compatible with your device and verify the package details. Download it, approve installation in Android and launch it. A Chinese build requires ARM64. On x86 emulators prefer the native upstream build. Starling requires Android 8 or newer; a compatible OS alone does not guarantee GPU support.

The app runs separately. Prepare your own authorized game files in Starling. No QCL credentials, Java worlds or runtimes are shared. For a resource pack, choose a single file and send it or copy a root-format ZIP to the Starling document provider’s `resourcepacks` directory. QCL verifies the new copy and never overwrites an existing file. Diagnostics and file access depend on the installed client exposing those components.
