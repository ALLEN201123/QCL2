# QCL 2 · 版本发布与升级

已发布的版本见 [GitHub Releases](https://github.com/ALLEN201123/QCL2/releases)，可由旧客户端发现的版本则取决于[二代更新索引](https://github.com/ALLEN201123/QCL2/blob/main/docs/releases/qcl2_version.json)。手机在进入首页时检查，也可从**工具 → 检查更新**手动检查或关掉自动检查。这是客户端拉取，不会静默安装，也不向一代用户推送。

## 哪个版本会收到提示

- **1.0.8 起**先读取[本仓库最近五条公开发布](https://api.github.com/repos/ALLEN201123/QCL2/releases?per_page=5)，再检查兼容索引，取可用升级中版本代码最高者。每个发布必须有匹配标签、预发布属性、附件名称、上传状态、规范下载路径、大小、SHA-256 和唯一身份行，例如 ``**Quanta Craft Launcher 2** · `com.qcl.launcher.v2` · versionCode 9``（见[本次版本说明](../../RELEASE_NOTES.md)）。以 `QCL2: ` 开头的不超过 420 字符的纯文本行用作更新简述；没有时显示该版本链接。草稿不会被选中。不要在核验完成前公开草稿。
- **兼容索引**只接受 `com.qcl.launcher.v2` 的 schema 2 清单。主地址为 [main 分支原始文件](https://raw.githubusercontent.com/ALLEN201123/QCL2/main/docs/releases/qcl2_version.json)。从 1.0.7 起，读取失败或首个响应没有可用升级时，会再通过 GitHub Contents API 读取同一文件。1.0.0 至 1.0.6 对有效的旧清单不会自动重试；需确保主入口同步。没有借用一代或 CE 服务器。
- Alpha 接收 Alpha、Beta 及稳定版；Beta 接收 Beta 和稳定版；稳定版只接收稳定版。选兼容通道中有当前架构文件、且 `versionCode` 大于本机的最高版本。`all` 对应 `universal`。跳过只影响启动时检查，不影响手动检查。
- 下载地址由客户端根据仓库、版本和架构拼出，清单不接受外部下载地址。下载时核对字节数与 SHA-256，安装前核对包名、版本和当前安装签名，最后交给 Android 确认。断网和清单无效不代表“已经是最新版”。
- 公开版本证书 SHA-256：`2c319796bc0bb73bf1e4b67b909226ebf828d14adffc05c36a93d6cabe91473b`。这是**证书指纹**，每个 APK 自身的 SHA-256 都不同。

## 命名约定

下表的后续版本只是命名示例，不代表已经发布。版本代码在所有通道间统一递增，标签和文件名区分大小写。

| versionName | channel | 标签 | 手机 ARM64 文件 |
| --- | --- | --- | --- |
| Alpha 1.0.0 | alpha | `qcl2-alpha-1.0.0` | `QCL2-Alpha-1.0.0-arm64.apk` |
| Beta 1.1.0 | beta | `qcl2-beta-1.1.0` | `QCL2-Beta-1.1.0-arm64.apk` |
| 1.1.0 | stable | `qcl2-1.1.0` | `QCL2-1.1.0-arm64.apk` |

## 首页与 Release 发布前核对

- 对照实际安装包更新中英文首页、发布说明和[账户说明](../qcl2/ACCOUNT_ACCESS.md)。在下载入口前说明独立项目身份、维护者、联系方式、登录可用性及已知限制。提交 App ID 申请不等于获得批准。
- 在声称支持已验证登录前，逐一复核启动、联机与服务器访问是否先验证身份及 Java 版所有权，包括失败、取消和切换账户的情况。不能用本地账户、第三方认证或服务器配置代替验证。
- 核对素材和下载源授权，不附带游戏客户端或修改过的游戏文件；检查截图、附件和日志中没有私人联系方式、设备码或访问令牌。文案勘误不改原标签、APK、签名、源码压缩包和更新索引；功能修复另发新版本。

## 维护者发布顺序

先看[构建说明](../qcl2/BUILD.md)。以下为 PowerShell 示例，从仓库根目录执行。用 Git、JDK 17、Python 3.9+、Android SDK Build Tools 34.0.0。`ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 指向 SDK；也可向检查工具传 `--build-tools`。每次使用新的、位于仓库之外的产物目录。

1. 同步 `main`。检查已发布索引和 [Releases](https://github.com/ALLEN201123/QCL2/releases)，确保不重复使用版本、标签和代码。更新 `QCL/build.gradle` 的 `versionCode` 与 `versionName`、版本说明、测试用例和相应页面。不要改包名、签名、现有下载规则或一代仓库。
2. 构建 `-Darch=arm64`、`arm`、`x86_64`、`x86`、`all` 五包。每次把 `QCL/build_alt/outputs/apk/release/` 中的产物复制到独立目录，避免下一轮构建清理前一包。发布版只能使用相同签名。可由可信的本地签名环境临时提供 `QCL2_SIGN_STORE`、`QCL2_SIGN_STORE_PASS`、`QCL2_SIGN_ALIAS`、`QCL2_SIGN_KEY_PASS`；也可用 `-Pqcl2Unsigned=true` 后离线签名。密钥和口令不进 Git、日志或 Release。默认调试证书不通过发布检查。
3. 在独立目录写好 UTF-8 更新说明 `notes.txt`，限 2,000 个 UTF-16 单元。运行[发布检查工具](../../tools/qcl2_release.py)。它只生成候选文件和校验和，没有上传权限，不自动执行推送。

```powershell
$d = '..\qcl2-out'
$candidate = "$d\candidate.json"
python -B -X utf8 tools/qcl2_release.py prepare --apks $d --notes "$d\notes.txt" --file $candidate
if ($LASTEXITCODE) { throw '检查版本、签名与五种架构' }
Copy-Item -LiteralPath $candidate -Destination tools/qcl2_version.example.json
python -B -X utf8 tools/test_release.py
if ($LASTEXITCODE) { throw '发布规则回归失败' }
$apks = (Get-ChildItem -LiteralPath $d -Filter '*.apk' -File).FullName
python -B -X utf8 tools/check_alpha.py @apks
if ($LASTEXITCODE) { throw '应用自检失败' }
```

4. 核对全部变更，提交源码、说明和测试快照 `tools/qcl2_version.example.json`。**此时不要改主分支的公开索引**。在确认源码提交后创建匹配标签，不重用旧标签。用工具输出的版本名构造前缀和标签；以下示例从候选文件读取。务必在干净的 Git 工作树中操作。

```powershell
$v = (Get-Content -Raw -Encoding utf8 -LiteralPath $candidate | ConvertFrom-Json).releases[0].versionName
$prefix = 'QCL2-' + $v.Replace(' ', '-')
$tag = $prefix.ToLowerInvariant()
if (git status --porcelain) { throw '请先核对并提交源码和测试快照' }
git tag $tag HEAD
if ($LASTEXITCODE) { throw '禁止重用已有标签' }
git archive --format=zip "--prefix=$prefix/" "--output=$d\$prefix-source.zip" $tag
if ($LASTEXITCODE) { throw '源码打包失败' }
python -B -X utf8 tools/qcl2_release.py sums --file $candidate --apks $d
if ($LASTEXITCODE) { throw '请复核发行文件' }
```

5. 人工检查远端为 `https://github.com/ALLEN201123/QCL2.git`，将源码提交和标签正常推送。创建[发布草稿](https://github.com/ALLEN201123/QCL2/releases/new)，附 **5 个 APK、对应的 `-source.zip` 和 `SHA256SUMS.txt`**。Alpha / Beta 必须选 Pre-release，不设为稳定版。先核对草稿内容再公开。
6. **先检查公开下载，再更新主分支的索引。** 这样客户端不会提前看到还在草稿中的包。`published` 读取公开 Release 的文件名、URL、大小与 GitHub 摘要。核对通过后，将候选文件单独提交到 `main`；不移动标签。`live` 同时核对两条读取路径。

```powershell
python -B -X utf8 tools/qcl2_release.py published --file $candidate
if ($LASTEXITCODE) { throw '下载未核实，保留上次公开索引' }
Copy-Item -LiteralPath $candidate -Destination docs/releases/qcl2_version.json
git diff -- docs/releases/qcl2_version.json
# 人工核对后，仅提交该索引并正常推送到 main。等缓存刷新后再执行：
python -B -X utf8 tools/qcl2_release.py live
```

7. 用上一公开版实测一次手动检查、跳过、重试和覆盖安装，确认数据还在；再用新版确认不会重复提示。首发没有更早的同签名公开版，不能以模拟升级代替真机覆盖测试。

遇到问题：未公开的草稿不要推送索引。对于已发布的问题包，只回退旧清单不能阻止 1.0.8 及以后直接发现该发布。应同时核对仓库中的公开状态并尽快发布更高版本的修正；已经更新的用户不会被自动降级。修复包必须提高 `versionCode` 并使用新标签。不要替换已有 APK、移动标签或强推历史。GitHub 匿名 API 可能限流，等待恢复后复核，不要把访问令牌写进应用。
