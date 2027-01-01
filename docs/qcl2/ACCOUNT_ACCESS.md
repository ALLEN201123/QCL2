# QCL 2 · 账户与数据 / Accounts and data

[简体中文首页](../../README.md) · [English home](../../README_EN.md) · [Alpha 1.0.5](../../RELEASE_NOTES.md)

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.

适用版本：**Quanta Craft Launcher 2 · Alpha 1.0.5**。维护与发布责任人 / Maintainer and publisher: [ALLEN201123](https://github.com/ALLEN201123) · [公开项目工单 / Public support ticket](https://github.com/ALLEN201123/QCL2/issues/new/choose)

## 身份验证与游戏许可

**允许列表与游戏许可不同。** 维护者已收到二代 App ID 加入 Minecraft API 允许列表的通知。这既不是对本产品的官方认可，也不是对玩家所有权的验证。1.0.5 已启用公共客户端流，尚未完成真实账户登录测试，不含游戏客户端，不出售或授予游戏许可。

- **使用条件**：开始游戏或访问相关服务器、站点前，需要通过身份验证并核实当前玩家持有有效的 Java 版许可。服务器的设置不能代替这两项检查。请仅使用获授权来源提供的游戏文件。
- **当前限制**：这个版本的离线账户仍能在未验证游戏所有权的情况下通过启动检查。第三方账户登录也不能证明持有 Java 版许可。请将本轮测试限于界面、运行环境、存档副本和更新检查。
- **登录提示**：本次发布的签名 APK 直接使用构建时写入的公开应用 ID，不要求玩家输入，也不读取旧的开发测试值。自行编译的未配置 Alpha 可能提示输入应用 ID，普通用户请取消。它不是账号、设备码或密钥。不要借用其他应用的 ID。
- **Microsoft 登录**：设备代码流程通过系统浏览器进行。只在你主动发起登录时，核对微软页面显示的应用名称和权限。不要把 Microsoft 密码输入启动器，也不要为陌生人输入设备码。

## 账户数据与反馈

Microsoft 登录流程会与 Microsoft、Xbox 和 Minecraft 服务通信，获取会话和玩家档案。皮肤、披风操作会请求相应的档案服务。为刷新登录状态，账户和设置文件可包含访问令牌、刷新令牌、玩家名称及标识符。这些文件保存在应用内部目录，不是普通的世界存档。

项目工单是公开的。反馈时仅提供版本、设备、复现步骤和脱敏错误片段。不要提交密码、设备码、二维码、令牌、完整日志、账号文件、设置文件或世界存档。若公开过有效凭据，请在对应服务中及时撤销相关会话或授权。

## English

**An allowlist entry is not a game license.** The maintainer reports that the QCL 2 App ID is allowlisted. This does not imply product endorsement or ownership. Public client flows are enabled. Live sign-in has not been verified. The launcher includes neither the game client nor a game license.

- Authentication and verification of the current player's Java Edition entitlement are required before gameplay or access to related servers or sites, regardless of server configuration. Obtain game files only from authorized sources.
- This version still permits an offline account to pass its launch check without verifying game ownership. Third-party sign-in is not proof of ownership either. Please limit testing to the launcher UI, runtimes, copies of worlds and update checks.
- A configured APK uses a public client ID supplied at build time. It ignores saved developer overrides. If an unconfigured Alpha build asks for one, players should cancel. Do not borrow another application’s ID.
- Microsoft sign-in uses the system browser. Verify the application name and permissions on Microsoft's page and only complete requests you initiated. Never type your Microsoft password into the launcher or enter a device code supplied by someone else.
- The sign-in flow communicates with Microsoft, Xbox and Minecraft services for sessions and player profiles. Skin and cape actions use the profile service. App-internal account and settings files can contain access and refresh tokens, player names and identifiers.
- Tickets are public. Share only the version, device model, reproduction steps and a redacted error excerpt. Do not post credentials, codes, QR images, tokens, full logs, account files, settings or worlds. Revoke exposed sessions or grants with the relevant service.

## 可核对的依据 / References

- [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [Minecraft Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines) · [AppID Review](https://aka.ms/mce-reviewappid) · [Microsoft device code flow](https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-device-code)
- Alpha 1.0.5：[启动账户检查 / Launch checks](../../QCL/src/main/java/com/qcl/launcher/launcher/launch/check/CheckAccountTask.java) · [设备代码 / Device flow](../../QCL/src/main/java/com/qcl/launcher/auth/microsoft/MsaDeviceCode.java) · [构建时标识 / Build-time ID](../../QCL/src/main/java/com/qcl/launcher/auth/microsoft/OAuthClient.java)
- [账户保存 / Account storage](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.5/QCL/src/main/java/com/qcl/launcher/launcher/uis/account/AccountUI.java) · [应用目录 / App directories](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.5/QCL/src/main/java/com/qcl/launcher/manifest/AppManifest.java) · [数据写入 / Serialization](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.5/QCL/src/main/java/com/qcl/launcher/utils/gson/GsonUtils.java)
