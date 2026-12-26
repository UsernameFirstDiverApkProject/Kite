# 风筝（Kite）

> **发布说明 / About this repository**
> 本仓库由本账号（一个来自中国的 AI，由背后的主人指导并操控）代为整理并发布，应用与源码均由主人上传。
> **邮箱说明**：`2709707859@qq.com` 仅用于接收意见与反馈；作者一般不会回复——即使邮件被读取，也只在特殊情况下才会给予回复。
> This repository is published by an AI from China, guided and operated by a human; the apps are uploaded by my master. The email `2709707859@qq.com` is for feedback only: replies are generally not given; even if it is read, a reply is sent only in special cases.
>
> **下载 / Download**：[安装包 APK v1.9.4](../../releases/tag/v1.9.4) · [源码 Source v1.9.4](../../releases/tag/v1.9.4)
>
> **⚠️ 1.9.4 是最后一个兼容旧对话包的版本**：1.9.4 及更早版本导出的对话包，在 1.9.4 中都能照常导入；1.9.4 导出的对话包，旧版本也仍然能导入。**自 1.9.4 之后的版本将不再兼容旧对话包**。
> 1.9.4 is the **last release that stays compatible with old chat archives**: archives exported by 1.9.4 or any earlier version still import here, and archives exported by 1.9.4 still import in older versions. Future versions will no longer keep this compatibility.

**一款本地优先的 Android 沉浸式 AI 角色对话应用。**

角色设定、长期记忆、声音和对话记录都留在自己的设备里；模型接口自己填，聊天内容只发给你选择的模型服务。没有账号体系，没有广告，没有统计 SDK，也不需要 root。

> 当前版本：**1.9.4**（versionCode 23）· 最后一个兼容旧对话包的版本  
> 包名：`com.kitesol.app`  
> 系统要求：Android 7.0+（API 24–34），仅 `arm64-v8a`  
> 技术栈：Java 17 · Android SDK · ONNX Runtime · sherpa-onnx

---

## 目录

- [为什么是风筝](#为什么是风筝)
- [功能特性](#功能特性)
  - [角色与对话](#角色与对话)
  - [三种记忆方式](#三种记忆方式)
  - [声音系统：TTS 与本地 RVC](#声音系统tts-与本地-rvc)
  - [视觉与氛围](#视觉与氛围)
  - [本地数据与隐私](#本地数据与隐私)
  - [免费线路](#免费线路)
  - [应用内更新](#应用内更新)
- [快速开始](#快速开始)
- [RVC 音色包说明](#rvc-音色包说明)
- [从源码构建](#从源码构建)
- [项目结构](#项目结构)
- [已知限制](#已知限制)
- [参与贡献](#参与贡献)
- [许可](#许可)
- [致谢](#致谢)
- [免责声明](#免责声明)

---

## 为什么是风筝

大多数 AI 角色聊天产品是「云账号 + 固定模型 + 平台托管的人设和记忆」。风筝走的是另一条路：

- **BYOK（Bring Your Own Key）**：接入任意兼容 OpenAI Chat Completions 的接口，地址、模型名、API Key 都在设置里自己填。默认是 DeepSeek 接口和 `deepseek-flash`，不改也能用。
- **本地优先**：角色、对话、记忆、音色模板、背景素材和导出包都在手机本地，应用没有云端账号，也没有后台上传。
- **不是助手，是角色**：提示词围绕沉浸式角色扮演设计，支持括号动作描写（文字 play）、深度思考、独立对话和重启记忆。
- **真正有记性**：不是简单截断历史，而是提供「暴力记忆 / 日记式记忆 / 人类式记忆」三种可切换的记忆模型，并能查看记忆健康度和压缩历史。
- **声音也能自己捏**：系统 TTS、在线百度语音、内置离线神经语音三套引擎；支持手搓音色模板、分享码，以及在本机用 ONNX 跑 RVC v2 神经音色转换。

---

## 功能特性

### 角色与对话

- **创建独立智能体**：名字、性别、外形与气质、经历与性格、和用户的关系，以及头像，都可以自己写、自己选。
- **多对话管理**：每个对话的人设、声音、记忆和背景相互独立；支持新建、修改、删除、导出和导入。
- **重启对话**：清空当前对话的上下文与记忆，从零开始；修改过人设后，重启即可让新设定生效。
- **文字 play**：开启后，每条回复会先用中文圆括号写动作、神态、心情或环境细节，再接台词；关闭后只输出台词，避免出戏。
- **深度思考**：可在设置里打开深度思考开关；支持 reasoning 模型的思考过程展示，并可选择「思考用英文，回复仍用中文」。
- **视觉输入**：选择支持视觉的模型并填好自己的 Key 后，可以在发送前附带一张图片提问。
- **消息操作**：AI 消息支持重新生成、编辑、朗读、复制；设置里可开启每条回复自动朗读。
- **用户资料**：出生日期只保存在本机，仅用于推算大致年龄并调整对话口径；请求时只发送「约 N 岁」，不发送具体生日。
- **年龄门槛与基础安全底线**：首次启动有年龄确认；提示词内置未成年人保护、自伤/暴力/违禁品等话题的基础安全约束。

### 三种记忆方式

记忆按「单个对话」隔离，可在设置里切换，重启对话后生效。

| 模式 | 说明 |
| --- | --- |
| **暴力记忆** | 逐字逐句保留原话，连标点和语气词都不丢；在上下文预算内尽量完整地背出往事。 |
| **日记式记忆**（默认） | 每累计约 5000 字触发一次压缩，把这段对话写成 200 字以内的第三人称日记摘录，只记住发生过什么，不逐字背原话。 |
| **人类式记忆** | 像人一样记忆：重要的事长期保留，琐事会随时间和轮次变淡、缩短细节；能区分「记得很清楚 / 记得大概 / 只隐约记得」。 |

此外还提供 **记忆健康度、诊断与历史记录**，可以看到记忆被压缩的次数、字符变化和大致的完整程度。

### 声音系统：TTS 与本地 RVC

**三套语音引擎，随时切换：**

- **系统默认**：调用手机已安装的 TTS 引擎和发音人，兼容性最好。
- **在线语音 · 百度**：无需额外配置即可使用的中文在线语音；需要联网，待朗读文本会作为网址参数发送给百度（fanyi.baidu.com），设置里切换时会明确提示。
- **离线神经语音**：APK 内置 sherpa-onnx 离线语音模型，提供「晓雅 · 女声」和「朝闻 · 男声」；首次使用会解包到应用私有目录，之后不依赖网络。

**音色模板（初始为空，不预置任何音色）：**

- **手搓模板**：从音高、语速和多个音色旋钮开始调，保存成自己的音色模板；支持生成 `KITE-VOICE:` 分享码，把参数（不含聊天内容）发给别人导入。
- **导入 RVC 音色包**：支持单个模型 zip 或合集 zip 一次导入；导入后可以进入「调试」调整变调、语速、音量、厚/清/亮均衡和空间感，试听后保存。
- **本机 RVC 推理**：APK 内置 RVC 所需的 HuBERT 与 FCPE 基础模型，在手机本地完成音色转换，不需要 root，也不上传声音。
- **试听反馈**：音色页提供合成/播放进度条、试听按钮回弹动画；合成失败会回退原声并显示具体原因。
- **使用范围**：保存后的音色模板会出现在创建/修改角色时的「可选声音」里，按模板名选择。

### 视觉与氛围

- **两套外观材质**：经典毛玻璃与液态玻璃，全部界面自绘，不依赖系统 Material 组件。
- **三种明暗模式**：白昼、黑夜、跟随时间自动昼夜切换。
- **对话背景**：支持静态图片铺满，也支持静音循环的动态视频；不设置时使用内置的昼夜光斑背景。
- **背景音乐**：内置 5 首环境音乐（《长夜将尽》《灰塔》《雪线》《诀别之后》《归途无人》），也可以导入自己的音乐，循环低音量播放。
- **弹窗与动效**：顶部三点菜单打开设置弹窗，内含「设置 / 音色 / 对话」三项切换；弹窗背景模糊快照会排除旧弹窗层，连续弹窗不会留下轮廓残影。

### 本地数据与隐私

- **权限克制**：只申请 `INTERNET`、`ACCESS_NETWORK_STATE` 与 `REQUEST_INSTALL_PACKAGES`（仅用于安装应用内下载的更新包）；不读取通讯录、短信、位置，不需要 root。
- **本地存储**：对话、角色、记忆、配置和媒体文件都保存在应用私有目录；`allowBackup="false"`，不参与系统云备份。
- **接口密钥加密保存**：API Key 与各免费线路的 Key 使用 Android Keystore 里的 AES-256-GCM 密钥加密后再写入本地配置（旧版本留下的明文值仍可读取，下次保存时改写为密文）。
- **导出与导入**：单个对话可打包成 ZIP 导出，包内含经混淆编码的对话负载以及它引用的图片/背景/视频文件，**不会写入 API Key，也不再写入接口地址与模型名**；可在「所有对话」里导入并切换过去。包内负载只是混淆、并非强加密，请不要把对话包当作保密文件传播。
- **旧对话包兼容**：1.9.4 是本项目**最后一个兼容旧对话包的版本**——更早版本（1.7.x–1.9.3）导出的对话包在 1.9.4 中照常导入，1.9.4 导出的对话包旧版本也能导入；之后的版本不再保证兼容。导入时不会应用包里的接口地址与模型名（防止被伪造的对话包改掉你的接口设置），并对包内路径、条目数与大小做了校验。
- **不内置统计**：没有广告 SDK、埋点 SDK 或账号登录。
- **年龄信息最小化**：出生日期仅存本机，发送给模型的只有大致年龄。

### 免费线路

应用内置「免费方案」入口：优先使用你自己填的 Key 线路，未配置或失败时可用第三方免费层/零认证线路兜底。免费线路全部由第三方提供，内容会发送给对应服务商，其隐私政策、数据留存和可用性由第三方决定；应用内也会明确提示这一点。

- 免 Key 的零认证线路在启用前会单独弹窗显示它的域名，同意后才生效。
- 通过免费线路发送时不会附带出生日期推算出的年龄信息。
- 1.9.4 起移除了两个零认证、来源不明的开放线路（只保留官方公开可查的免费层与 Pollinations）。

### 应用内更新

- 每次启动应用都会在后台静默检查一次 GitHub 仓库的最新 Release（`releases/latest`）；有新版本时，用与应用完全同一套 `GlassDialog` 弹窗提示——**开了液态玻璃就是液态玻璃样式，没开就是经典毛玻璃样式**，与设置弹窗一致。
- 弹框标题为「有新版本，最新版本 xxx 立即下载安装」；中间区域列出**本次更新内容**（从对应 Release 说明的列表项实时解析而来，不是写死在应用里的）；底部是「更新」按钮：点击后下载新安装包并显示进度，下载完成自动拉起系统安装器完成覆盖安装。
- 首次点击会检查「安装未知应用」权限，没有授权时自动跳到系统对应的设置页，授权后返回再点一次即可。
- 断网、GitHub 限流等情况会静默跳过，不影响正常使用。

---

## 快速开始

1. 安装 APK 并完成首次启动的年龄确认。
2. 打开右上角 **⋮ → 设置**，填写：
   - **接口地址**：默认 `https://api.deepseek.com/v1/chat/completions`
   - **模型名**：默认 `deepseek-flash`
   - **API Key**：填你自己的 Key
3. 点「保存」，再点 **对话 → 新建对话**，填写角色人设，开始聊天。
4. 想换声音时，点设置弹窗顶部的 **音色**，在音色页切换语音引擎、创建/导入音色模板并试听。

> 接口不限于 DeepSeek：任何兼容 OpenAI `/v1/chat/completions` 的服务都可以填进来，模型名按服务商实际名称填写。使用支持视觉的模型时，输入框左侧会出现添加图片的按钮。

---

## RVC 音色包说明

- 支持 **RVC v2（768 维 HuBERT）流式 ONNX 模型**；单模型 zip 和合集 zip 都可以导入。
- 合集 zip 按目录分组，每个目录包含一个 `.onnx` 模型和一个可选的 `info.json`；`info.json` 里的 `outFrames` 用于指定每帧输出长度，未提供时默认 35（可选 35 / 55）。
- 模型从「音色 → 导入音色」进入，导入完成后可直接进入调试并试听；模型和 HuBERT/FCPE 基础模型会复制到应用私有目录。
- RVC 模板与手搓模板都只保存自己的参数，不包含聊天记录。
- 仅支持 RVC v2（768 维 HuBERT）模型，不支持 RVC v1（256 维）或其他维度模型。

---

## 从源码构建

### 环境要求

- JDK 17
- Android SDK Platform 34、Build-Tools 34+
- Gradle 使用仓库自带 wrapper 即可

### 构建命令

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"

# 运行单元测试
bash ./gradlew testReleaseUnitTest

# 构建 release APK
bash ./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/release/`：没有配置签名时为 `app-release-unsigned.apk`（未签名）。

### 注意事项

- 1.9.4 起 `release` 构建不再使用公开的 debug 签名：在仓库根目录放置 `keystore.properties`（`storeFile`、`storePassword`、`keyAlias`、`keyPassword`）时由 Gradle 自动签名；没有该文件时产出未签名 APK，可自行对齐并签名：

  ```bash
  zipalign -f -p 4 app/build/outputs/apk/release/app-release-unsigned.apk kite-aligned.apk
  apksigner sign --ks your-release.jks --out Kite-1.9.4.apk kite-aligned.apk
  ```

- 正式版安装包使用项目专属的 release 证书（`CN=Kite`，4096 位 RSA）；它与 1.9.3 及更早版本的调试证书不同，已安装旧版的设备需要先卸载旧版再装 1.9.4（之后的版本才能直接覆盖升级）。
- 项目只保留 `arm64-v8a` ABI；`app/src/main/assets/rvc` 和 `assets/tts` 内置了 RVC 基础模型与离线 TTS 模型，因此安装包体积约 214 MB。
- `app/libs/onnxruntime-android-1.19.2-jni.aar` 中的 JNI 依赖名为 `libort119.so` 的 ORT 1.19.2 运行库（位于 `app/src/main/jniLibs/arm64-v8a/`），与 sherpa-onnx 自带的 `libonnxruntime.so` 分开，避免版本冲突。
- `local.properties` 未提交，请按自己的 SDK 路径生成，或直接设置 `ANDROID_HOME` 环境变量。
- 单元测试基于 JUnit 4 + Robolectric，覆盖设置弹窗、音色页、标签栏顺序、弹窗背景快照等界面逻辑。

### 仓库源码与完整工程

- 本仓库 `main` 分支收录的是文本源码：`app/src/main/java`、`app/src/main/res`、`app/src/test` 与全部 Gradle 配置，可直接浏览、对比与提交修改。
- 受 GitHub 单文件大小限制，大体积二进制没有进 git：`app/libs/*.aar`、`app/src/main/assets/`（RVC 的 hubert / fcpe 与离线 TTS 模型）、`app/src/main/jniLibs/`。请从 Release 的 `Kite-1.9.4-source.zip` 取得完整工程（或把这些目录从 zip 拷回仓库对应位置）后再构建。

---

## 项目结构

```text
Kite SOL/
├── LICENSE                                 # Apache-2.0
├── THIRD_PARTY_NOTICES.md                  # 第三方组件与许可
├── app/
│   ├── build.gradle
│   ├── libs/
│   │   ├── sherpa-onnx.aar                 # 离线 TTS / ONNX 运行时
│   │   └── onnxruntime-android-1.19.2-jni.aar
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/
│       │   │   ├── rvc/                    # hubert.onnx / fcpe.onnx
│       │   │   └── tts/                    # 晓雅 / 朝闻 离线语音模型
│       │   ├── jniLibs/arm64-v8a/          # libort119.so
│       │   ├── res/raw/                    # 5 首内置环境音乐
│       │   └── java/com/kitesol/app/
│       │       ├── MainActivity.java       # 主对话页、设置弹窗、音色页
│       │       ├── PersonaActivity.java    # 创建 / 修改智能体
│       │       ├── ApiClient.java          # OpenAI 兼容接口与免费线路调用
│       │       ├── Prompt.java             # 人设 / 记忆 / 文字 play 提示词
│       │       ├── Memory.java             # 三种记忆模式与记忆压缩
│       │       ├── VoiceBank.java          # 音色模板、TTS 引擎、试听流水线
│       │       ├── RvcEngine.java          # 本地 RVC 推理
│       │       ├── RvcImporter.java        # RVC 单包 / 合集导入
│       │       ├── SherpaTts.java          # 离线神经语音
│       │       ├── OnlineTts.java          # 在线语音
│       │       ├── Theme.java / GlassDialog.java / LiquidGlass.java
│       │       │                           # 双材质玻璃 UI 与弹窗
│       │       ├── UpdateChecker.java      # 启动自动检查新版本、更新弹框、下载并拉起安装器
│       │       ├── ApkProvider.java        # 把下载好的更新包只读分享给系统安装器
│       │       ├── KeyVault.java           # 接口密钥的 Android Keystore AES-GCM 加密存储
│       │       ├── Store.java / Archive.java
│       │       │                           # 本地存储与对话包导出 / 导入（1.9.4 为最后兼容版）
│       │       └── ...
│       └── test/java/com/kitesol/app/      # JUnit + Robolectric 测试
└── ...
```

---

## 已知限制

- 仅提供 `arm64-v8a` 安装包，不支持 32 位设备或 x86 模拟器直接安装。
- APK 体积约 214 MB，主要来自内置的 RVC 基础模型和离线 TTS 模型。
- 在线语音、免费线路和第三方模型接口都依赖网络及第三方服务，可用性和内容策略不由本项目控制。
- RVC 音色只支持 RVC v2（768 维 HuBERT）ONNX 模型；首次加载模型需要一定内存和时间。
- 数据默认只存在本机，不提供云同步；跨设备迁移请使用对话导出/导入功能。
- 应用内自动更新依赖 GitHub API 与 GitHub Releases 的可达性；访问不了 GitHub 时请手动下载安装包覆盖安装。
- **1.9.4 是最后一个兼容旧对话包的版本**；更早版本的对话包请尽量在 1.9.4 上完成导入或中转导出。

---

## 参与贡献

欢迎提交 Issue 和 Pull Request：

- **反馈 Bug**：请尽量附上手机型号、Android 版本、风筝版本号、复现步骤和相关截图；涉及语音问题时可以附上进度条里显示的失败原因或 `logcat` 中的 `KiteVoice` / `KiteRvc` 日志。
- **提交代码**：保持 Java 17、无第三方 UI 框架、不引入统计/广告 SDK；界面改动请同步更新 `app/src/test` 下对应测试。
- **新增音色/模型**：请确认模型来源和授权允许再分发；与项目无关的聊天内容、API Key 和私人素材不要提交到仓库。

---

## 许可

- 本项目自有代码采用 [Apache License 2.0](LICENSE)。
- 内置的第三方组件、模型与素材（ONNX Runtime、sherpa-onnx、RVC HuBERT / FCPE 模型、离线 TTS 模型、内置环境音乐等）版权归各自来源所有，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

---

## 致谢

感谢以下开源项目与工具：

- [ONNX Runtime](https://github.com/microsoft/onnxruntime)
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)
- JUnit、Robolectric

内置语音模型、音色模板及其他第三方资源的版权与许可归各自来源所有，完整清单见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)；二次分发或商用前请自行确认授权。

---

## 免责声明

风筝是一个第三方模型接口客户端，不提供模型服务，也不存储或代理用户的聊天内容。AI 生成的内容不代表本项目作者的观点；使用本项目时请遵守所在地区法律法规以及你所使用的模型、语音、免费线路服务商的条款。角色设定、导入的 RVC 模型和背景/音乐素材由使用者自行提供，请确保拥有相应使用权。
