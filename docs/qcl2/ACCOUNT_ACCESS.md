# QCL 2 · 账户与数据 / Accounts and data

[简体中文首页](../../README.md) · [English home](../../README_EN.md) · [Alpha 1.0.0](../../RELEASE_NOTES.md)

> **非 Minecraft 官方产品。未经 Mojang 或 Microsoft 批准，与二者无关联。**
>
> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.

适用版本：**Quanta Craft Launcher 2 · Alpha 1.0.0**。维护与发布责任人 / Maintainer and publisher: [ALLEN201123](https://github.com/ALLEN201123) · [公开项目工单 / Public support ticket](https://github.com/ALLEN201123/QCL2/issues/new/choose)

## 身份验证与游戏许可

**提交申请不等于获批。** QCL 2 已提交 App ID 审核申请，尚未确认获批。Alpha 1.0.0 未内置获批的客户端 ID，尚未完成真实账户登录测试。启动器不包含游戏客户端，不出售或授予游戏许可。

- **使用条件**：开始游戏或访问相关服务器、站点前，需要通过身份验证并核实当前玩家持有有效的 Java 版许可。服务器的设置不能代替这两项检查。请仅使用获授权来源提供的游戏文件。
- **当前限制**：这个版本的离线账户仍能在未验证游戏所有权的情况下通过启动检查。第三方账户登录也不能证明持有 Java 版许可。请将本轮测试限于界面、运行环境、存档副本和更新检查。
- **登录提示**：客户端 ID 标识应用，不是账号、游戏许可或设备验证码。Alpha 中的 ID 输入框仅用于开发测试。普通用户遇到此提示请取消，不要借用其他应用的 ID。
- **Microsoft 登录**：设备代码流程通过系统浏览器进行。只在你主动发起登录时，核对微软页面显示的应用名称和权限。不要把 Microsoft 密码输入启动器，也不要为陌生人输入设备码。

## 账户数据与反馈

Microsoft 登录流程会与 Microsoft、Xbox 和 Minecraft 服务通信，获取会话和玩家档案。皮肤、披风操作会请求相应的档案服务。为刷新登录状态，账户和设置文件可包含访问令牌、刷新令牌、玩家名称及标识符。这些文件保存在应用内部目录，不是普通的世界存档。

项目工单是公开的。反馈时仅提供版本、设备、复现步骤和脱敏错误片段。不要提交密码、设备码、二维码、令牌、完整日志、账号文件、设置文件或世界存档。若公开过有效凭据，请在对应服务中及时撤销相关会话或授权。

## English

**Review is not approval.** The QCL 2 App ID was submitted for review. Approval is not confirmed. Alpha 1.0.0 ships without an approved Microsoft client ID. Live sign-in has not been verified. The launcher includes neither the game client nor a game license.

- Authentication and verification of the current player's Java Edition entitlement are required before gameplay or access to related servers or sites, regardless of server configuration. Obtain game files only from authorized sources.
- This version still permits an offline account to pass its launch check without verifying game ownership. Third-party sign-in is not proof of ownership either. Please limit testing to the launcher UI, runtimes, copies of worlds and update checks.
- A client ID identifies an application. It is not a player account, device code or license. The Alpha prompt is for developer testing. As a player, cancel that prompt. Never borrow another application's ID.
- Microsoft sign-in uses the system browser. Verify the application name and permissions on Microsoft's page and only complete requests you initiated. Never type your Microsoft password into the launcher or enter a device code supplied by someone else.
- The sign-in flow communicates with Microsoft, Xbox and Minecraft services for sessions and player profiles. Skin and cape actions use the profile service. App-internal account and settings files can contain access and refresh tokens, player names and identifiers.
- Tickets are public. Share only the version, device model, reproduction steps and a redacted error excerpt. Do not post credentials, codes, QR images, tokens, full logs, account files, settings or worlds. Revoke exposed sessions or grants with the relevant service.

## 可核对的依据 / References

- [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [Minecraft Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines) · [AppID Review](https://aka.ms/mce-reviewappid) · [Microsoft device code flow](https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-device-code)
- Alpha 1.0.0：[启动账户检查 / Launch checks](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/QCL/src/main/java/com/qcl/launcher/launcher/launch/check/CheckAccountTask.java#L50-L79) · [设备代码 / Device flow](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/QCL/src/main/java/com/qcl/launcher/auth/microsoft/MsaDeviceCode.java#L14-L18) · [玩家档案 / Player profile](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/QCL/src/main/java/com/qcl/launcher/auth/microsoft/Msa.java#L26-L55)
- [账户保存 / Account storage](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/QCL/src/main/java/com/qcl/launcher/launcher/uis/account/AccountUI.java#L161-L169) · [应用目录 / App directories](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/QCL/src/main/java/com/qcl/launcher/manifest/AppManifest.java#L38-L46) · [数据写入 / Serialization](https://github.com/ALLEN201123/QCL2/blob/qcl2-alpha-1.0.0/QCL/src/main/java/com/qcl/launcher/utils/gson/GsonUtils.java#L51-L61)
