# 浮音 · MR 手碟

面向 PICO Space Pro（PICO OS 6）的原生 Kotlin 应用。使用 PICO Spatial SDK 6.3.4，在桌面共享空间打开可与其他应用并排的立体手碟。模型和声音都随应用打包。

靠近后用系统识别的指尖点触音区，也可凝视捏合或用手柄射线点按。用 PICO 的立体窗口控件移动或缩放整个窗口。「外观」可以切换九音、十音和四种钢壳外观。盘面刻字可选关闭、音名或简谱。简谱以中央 D4 为 1，上下的点区分八度。「指尖轨迹」默认关闭，使用系统在盘面点触附近提供的位置采样。

点「摆放」选择「桌面」或「腿上」，捏住盘沿的小把手微调窗口里的手碟。也可以点「拉近」或「推远」。松手后固定位置，两种摆法分别记住各自的微调。「复位」恢复当前摆法的默认位置。点「完成」回到演奏。

点「曲库」在原面板里浏览曲目。手指贴近列表上下拖动，或看向列表捏合拖动。跟弹时，下一音会在盘面泛起淡金色柔光。弹对后自动前进，也可以用「上一段」「下一段」跳到指定段落。切换到简谱时，跟弹页和盘面都使用相同的简谱记号。点「自由演奏」关闭提示。公版曲的旋律经过移调或八度调整。详见 [曲谱来源与许可](app/src/main/assets/Handpan/Score-Credits.md)。

### 导入曲谱

在「曲库 → 导入曲谱」选择 UTF-8 编码的 `.txt` 文件。第一行写曲名，后面的音以空格或小节线分隔。采用 `1=D4`。逗号表示低八度，撇号表示高八度，`b` 表示降号。例如：

```text
我的音区练习
5, 1 2 b3 | 4 5 b6 b7 | 1' b7,
```

也可以写盘面音名，如 `D4 E4 F4 Bb4`。导入按音符顺序跟弹。遇到盘面上没有的音，应用会指出该音，便于先把旋律改编到九音或十音的范围。用到 C4 的曲谱会在选中时切换到十音。导入的曲目保存在当前设备，同名的本地曲目会被新文件替换。

### Vibe Lab 构建

在仓库根目录使用 JDK 17 和 Android SDK Platform 35 构建：

```sh
./gradlew assembleRelease
```

Windows 使用 `.\gradlew.bat assembleRelease`。产物为 `app/build/outputs/apk/release/app-release-unsigned.apk`，由 Vibe Lab 云端签名。项目已包含运行所需的模型、音效及曲谱资源，构建时直接使用这些资源。

在 Vibe Lab 选择技术栈「Android Spatial」、内容分类「应用」，填写 GitHub 仓库地址及 `git rev-parse HEAD` 返回的完整提交 ID。详见 [PICO Vibe Lab 提交要求](https://developer-cn.picoxr.com/document/distribute/pico-vibelab-requirements/)。

### 本地调试

在 Android Studio 中打开项目，或使用 JDK 17 与 Android SDK Platform 35 构建调试版。Windows 项目路径包含中文时可使用以下参数：

```powershell
.\gradlew.bat '-Pandroid.overridePathCheck=true' :app:assembleDebug
```

调试 APK 生成于 `app/build/outputs/apk/debug/app-debug.apk`。在头显启用开发者模式和 USB 调试后可用 `adb install -r app/build/outputs/apk/debug/app-debug.apk` 安装。

用 `node tools/generate-assets.mjs` 可重新生成 3D 模型。实录来自 FreePats，采用 CC0 1.0。采样映射和录音署名见 [录音说明](app/src/main/assets/Handpan/Audio-Credits.md)。













外观参考了 [Ayasa Ember Steel 手碟](https://ayasainstruments.com/ember-steel) 和 [Meinl Sonic Energy 钢制手碟图册](https://meinl.de/content/sonic-energy/service/downloads/catalog/Meinl_Sonic_Energy_Catalog_2024.pdf#page=34)。盘壳、材质贴图与环境光资源均由本项目生成。
