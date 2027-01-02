# GL4ES 远古版颜色修复 / Legacy vertex colors

QCL 2 沿用 QCL 1.7.6 的两套内置库。修复最早来自一代 1.7.2（提交 `6102237f269fb55173986e584cc3e2cc3a1b0f59`）。旧版二代仓库只带编好的库，在 Java 源码里搜不到这行 C 代码。Alpha 1.0.4 补上原始差异及回归检查，**不是首次修复，也不需要玩家手动换库**。

| 选择器 | 启动 ID | 随包文件 | 可应用的源码差异 |
| --- | --- | --- | --- |
| Holy GL4ES | `opengles2` | `libgl4es_114.so` | [gl4es 1.1.6](holy-c3f-v3f.patch) · [许可](LICENSE.holy) |
| Krypton Wrapper | `ng_gl4es` | `libng_gl4es.so` | [NG-GL4ES](ng-c3f-v3f.patch) · [许可](LICENSE.ng) |

## 为什么天空或三角形会串色？

在两份源码的 `src/gl/gl4es.c` 中，`gl4es_glInterleavedArrays` 的 `GL_C3F_V3F` 分支错误地把位置当作 4 个分量。正确的一行数据是 **RGB 三个 float，紧跟 XYZ 三个 float**。将 `vert = 4;` 改为 `vert = 3;` 后，位置从第 12 字节开始，隐式步长从 28 恢复成 24 字节。显式步长仍由调用者决定。这不是交换红蓝通道，也与人类动作、鼠标或存档无关。

## 复查预编译库

在源码根目录运行。普通检查不依赖第三方模块；给出 APK 后同时检查它的架构和库。完整输入与运行时检查仍是 `tools/verify_input.py`，原始 `input-1.7.6.json` 未变。

```text
python -B tools/renderer/verify_gl4es.py
python -B tools/verify_input.py
python -B tools/renderer/verify_gl4es.py --execute QCL2-Alpha-1.0.4-universal.apk
```

最后一条可选，使用 `pyelftools 0.33`、`unicorn 2.1.4`。它只对已锁定摘要的 ELF 运行 CPU 测试，拦下 GL 客户端状态切换，记录指针调用或内联写入的顶点数组字段。覆盖四个 ABI 的两套库，校验隐式步长 24、自定义步长 40，以及独立的 `GL_V3F` 步长 12。不能代替实际 GPU 的显示结果。

两份补丁分别在对应上游源码副本的根目录用 `git apply --check` 再 `git apply`，**不是**在 QCL 的根目录应用。若上游已是 3，勿重复修改。历史 Holy 库保留了 `_114` 文件名，不能由文件名推断所用源码。以下为目标 C 文件的 SHA-256，不代表整个上游工程版本。

| 源码 | 修改前 | 修改后 |
| --- | --- | --- |
| Holy | `354a3407e27b3b71af94e9fbe591c25631f488dc2f1a06a9adb59de42c0586f4` | `64a4bc1ef3fa46dd492145bc6b7e94eb09ace6359be8fa61ac2826474e7eb5fd` |
| NG | `b2fe3a62eab6db585942254cc1c2972d5b92fba8bfdd03e6a64b65a1e1a796c2` | `ed5adb23764a3fb7e4608a33650e830b165a97cf4e92bb124c9886776f333d00` |

## 实际选择与测试

- [实例版本识别](../../QCL/src/main/java/com/qcl/launcher/launcher/q2/RendererVersion.java)优先读取游戏元数据。文件夹名以 a、b、c 开头不是远古版的充分条件。没有可靠版本时提示未识别，不虚构版本。
- [驱动探测](../../QCL/src/main/java/com/qcl/launcher/launcher/q2/RendererCatalog.java)使用当前 ABI 和目录。检测文件和系统声明不等于在真机上创建了图形上下文。可进入缺库的详情页查看文件名，不能应用。
- 保存前重新检查目录、原配置、驱动和依赖。配置在别处变更时先重新打开面板。测试时可在设置页和长按面板之间切换，确认不同版本或全局值不会串写。

- 长按启动或进入版本设置，只改选中的版本。先浏览再应用。首次启用独立设置要确认；关闭或取消不落盘。「跟随全局」仅清空独立渲染器字段。通用设置只写全局；未启用的版本配置不覆盖全局选择。Android 7.x 仅展示实际走的 Holy，不把兼容选择写回原配置。
- [选择逻辑](../../QCL/src/main/java/com/qcl/launcher/launcher/q2/RendererSelection.java)和[设置面板](../../QCL/src/main/java/com/qcl/launcher/launcher/q2/RendererPanel.java)在启动器层。原有 Java/JNI 加载器、触控和鼠标保持不变。只给内置 Holy 和 Krypton 标注颜色修复，不替外部插件、VGPU、Mesa 或 MobileGlues 作保证。
- [Robolectric 测试](test/RendererTest.java)需要 4.12.2、发行包资源、对应版本的编译类以及临时测试目录 `-Dqcl.fixture=...`。将一套 APK ABI 的库解到测试目录的 `native/`，不得指向用户游戏目录。测试用影子替代本机 JNI 初始化、dlopen 和 Android 的 Os.rename（在主机上执行原子移动），验证从设置到加载库名的路由和横屏 UI。它不是运行了 Android 本地驱动。
- 真机复核：在 Android 8 以上分别选两种内置库，进入同一个远古实例转动视角，观察天空、地形边缘和靠近地平线的三角形。切到第二个实例后确认全局选择未变。Android 7 应仅显示 Holy。反馈时附机型、Android 版本、渲染器和版本号，不要附凭据。

## rd-161348 人类动作

这是独立问题：时间和随机相位相加后转成 float，会丢失相邻帧的细微变化。[HumanMotion](../qcl2zh/java/dev/qcl2/zh/HumanMotion.java) 只在匹配的构造函数退出时把相位减去整周期。不会改变骨骼位置、速度、游戏 JAR 或 G 键绑定。仅对核对过的客户端指纹和兼容元数据启用。对照测试可加 `-Dqcl2.humanMotion=false`，完全退出再启动，按 G 生成几个人比较动作。其它旧版不会仅凭名称套用它。
