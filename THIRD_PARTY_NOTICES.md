# QCL（Quanta Craft Launcher / 量子方块启动器）第三方组件与开源合规说明

## Starling Android 集成 / External application

QCL 2 仅通过发行元数据、Android 系统安装器、显式 Intent 和系统文档选择器与 [Starling](https://github.com/starling-client/starling) 交互。参考用户指定的[中文本地化项目](https://github.com/kuangxing6367/starling-zh-cn)与[中文发行项目](https://github.com/wenrongxx/starling-zh-cn)。不内嵌第三方 APK、汉化源码、翻译表、游戏文件或账户信息。各独立软件和资源遵循各自的许可。详见[安装与接口说明](docs/qcl2/STARLING.md)。

QCL 2 uses public release metadata and Android inter-app interfaces. It does not redistribute the Starling binaries, localization tables or game assets. The external packages and their resources remain subject to their respective licenses.

## QCL 2 旧版汉化资源来源

本次公开测试的旧版文字数据由原 QCL 工程的文本表和位图字模整理而来：原 `tools/legacy_cn/en2zh3.tsv`、`cn_b173` 的语言资料、字宽与字形位图等，仅作为数据来源。对应整理结果为 `tools/qcl2zh/data/book.tsv` 和 `glyphs.qf`，字模转换器在 `tools/qcl2zh/convert/`。运行时组件是新实现，未将客户端 JAR、反编译游戏源码或一代替换类作为新补丁打包。

原始数据权利归各自权利人，工程自身许可不等同于对第三方字模和语言资源的再许可。数据来源：[QCL 1.7.6](https://github.com/ALLEN201123/Quanta-Craft-Launcher/tree/6f9dbdc4ad808afae0e7b3fc9d396cb54af776d1) 的文本表、语言文件与字模。整理时所用 228 个输入文件与该标签对应的 Git 对象一致。来源比对不是第三方的额外授权；再分发时请分别核对素材许可。

## Android 7 证书兼容

仅在 32 位 Android 7 变体中使用两份 [ISRG 公开根证书](https://letsencrypt.org/certificates/)（X1、X2），保留平台信任验证；文件为公开 DER 证书，不包含私钥。x86 解包工具取自项目原先内置的 JRE 8 x86 归档，未替换 Java 运行库。

本候选沿用原有 1.0.4 中文补丁。游戏客户端和背景音乐均不随此次补丁提供。

## 本项目自身的许可
QCL 是基于 **HMCL-PE**（Hello Minecraft! Launcher Pocket Edition）重构的衍生作品。
本项目以 **GNU GPL-3.0** 授权（继承 HMCL-PE），
完整协议全文见工程根目录的 `LICENSE`。

### 发布者的义务（GPL-3.0）
1. **分发（发布 APK / 任何形式分发）时必须同时提供完整对应的源码**（可放到公开仓库并在下载页给出链接）。
2. 保留所有版权声明与许可声明（本文件与 `LICENSE` 必须随源码一起提供）。
3. 若修改了上游代码，需以 GPL-3.0 兼容许可开放修改后的源码。

### HMCL-PE 继承声明（历史来源的附加条款）

QCL 的 **1.1.0 及更早版本**基于 **HMCL-PE（Hello Minecraft! Launcher: Pocket Edition）**，
原作者 **Tungs**（bilibili 18115101，HMCL-dev 组织维护）。因历史代码在旧版本中尚未完全清除，
依据 GPL-3.0 第 5(c) 条，特此**完整保留并公示 HMCL-PE 的原始许可声明**如下：

> HMCL-PE is free software: you can redistribute it and/or modify it under the terms of the
> GNU General Public License as published by the Free Software Foundation, either version 3
> of the License, or (at your option) any later version.
>
> HMCL-PE is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
> without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
> See the GNU General Public License for more details.
>
> You should have received a copy of the GNU General Public License along with HMCL-PE.
> If not, see <https://www.gnu.org/licenses/>.

- HMCL-PE 已**停止维护**；使用本启动器（QCL）遇到的问题，HMCL-dev 不负责，请联系 QCL 开发者。
- HMCL-PE 的第三方组件（Boat、PojavLauncher、Hin2n、authlib-injector、nide8auth、
  forge-install-bootstrapper、TouchInjector）的许可，按其各自仓库声明，另见下方第三方清单。

> **关于多人联机组件 Terracotta**：它按**其自身的 AGPL-3.0** 提供（见下表），
> 属于独立的第三方组件；**本项目自身的许可仍为 GNU GPL-3.0**。
> 这与 FCL（FoldCraftLauncher）的处理方式一致 —— FCL 同样内嵌 Terracotta，
> 其 LICENSE 同样保持 GNU GPL-3.0，只在第三方清单中如实标注 Terracotta 为 AGPL-3.0。

## 第三方组件清单
| 组件 | 作者 / 来源 | 许可 | 用途 |
|---|---|---|---|
| HMCL-PE | Tungs（B 站 18115101） | GPL-3.0 | 本项目的前身与代码基础 |
| PojavLauncher | PojavLauncherTeam（已归档，后继 Amethyst-Android） | LGPL-3.0 | JVM 启动、LWJGL 移植、caciocavallo 等 |
| Boat（Cosine / 摆渡人后端） | Cosine 相关作者 | 见其仓库 | 另一套启动后端与 lwjgl2 移植 |
| LWJGL 2 / 3 | LWJGL 团队 | BSD-3-Clause | OpenGL / 输入 / 音频绑定 |
| GL4ES | ptitSeb 等 | [MIT](tools/renderer/LICENSE.holy) | Holy GL4ES · [远古版顶点颜色修复](tools/renderer/) |
| NG-GL4ES | Sebastien Chevalier、Ryan Hileman、BZLZHH | [MIT](tools/renderer/LICENSE.ng) | Krypton Wrapper · [对应补丁](tools/renderer/ng-c3f-v3f.patch) |
| OpenAL Soft | kcat 等 | LGPL-2.0 | 音频 |
| OpenJDK / 移动端 JRE 构建 | OpenJDK、FCL 项目 | GPL-2.0 with Classpath Exception | Java 运行时 |
| **FoldCraftLauncher (FCL)** | **FCL-Team** | **GPL-3.0** | **部分实现参考/借用**：Java 运行时的选择与安装、authlib-injector 的引入与校验等（详见下方说明） |
| **Terracotta**（`net.burningtnt.terracotta` JNI 封装） | **BurningTNT** | **AGPL-3.0** | 多人联机（NAT 穿透 / 组网 / 房间邀请码） |
| **EasyTier**（Terracotta 模块内嵌的组网底层） | EasyTier 项目 | LGPL-3.0 | 组网底层 |
| BMCLAPI | bangbang93 | 见其服务说明 | 国内下载镜像 |
| mcmod.cn（MC 百科） | mcmod.cn | 见其站点说明 | 百科链接 |
| Minecraft（游戏资源/贴图，仅作图标与界面参考） | Mojang / Microsoft | 专有资产，遵循 Minecraft EULA | 本项目不分发游戏本体 |

## ⚠️ 关于 FCL（FoldCraftLauncher）的代码/思路借用说明
QCL 在实现下列功能时，**参考并借用了 FCL（FoldCraftLauncher，FCL-Team）的开源代码与设计思路**：

1. **Java 运行时的选择与安装**：按版本所需 Java 大版本 + 设备实际架构选择并安装对应运行时。
2. **authlib-injector 的引入与校验**：注入前读取 jar 的 Manifest
   （校验 `Implementation-Title` / `Build-Number` / `Premain-Class`），校验不通过则不注入 `-javaagent`；
   以及把内置 jar 升级到与 Java 21+ 兼容的新版本。
3. **部分接口/流程设计**参考了 FCL 的对应实现。

FCL 以 **GPL-3.0** 授权。若你需要 FCL 的源码或其许可全文，请见其官方仓库
<https://github.com/FCL-Team/FoldCraftLauncher>。
在此对 FCL 的作者与社区致以诚挚谢意。

## 署名位置
启动器内「设置 → 关于」页已列出：BMCLAPI、MC 百科、原版项目（HMCL-PE / Tungs）、
本作作者（Rod123456）、**Terracotta / BurningTNT** 与 **FoldCraftLauncher（FCL-Team）**，
以及 GPL-3.0 说明。

## 多人联机的使用限制（合规与免责）
多人联机功能仅限 **中国大陆地区** 使用；在境外使用本功能，本启动器不承担任何责任，
并可能带来法律风险，由使用者自行评估与承担。开启前会在启动器内弹出协议与免责声明并要求确认。

1. **分发必须提供对应源码** —— 其 Rust 源码已随本仓库提供在 `third_party_sources/Terracotta/`。
