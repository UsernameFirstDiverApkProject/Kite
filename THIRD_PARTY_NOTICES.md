# 第三方组件与许可说明（风筝 / Kite）

风筝（`com.kitesol.app`）的**自有代码**以 [Apache License 2.0](LICENSE) 发布（见仓库根目录 `LICENSE`）。
应用内置或依赖的第三方组件、模型与素材，其权利归各自作者所有，许可与来源以下表为准（如与原始项目声明不一致，以原项目为准）：

| 组件 / 文件 | 用途 | 许可证（以原项目为准） | 说明 |
| --- | --- | --- | --- |
| [ONNX Runtime](https://github.com/microsoft/onnxruntime) `app/libs/onnxruntime-android-1.19.2-jni.aar`、`jniLibs/arm64-v8a/libort119.so` | 在手机上运行 RVC 音色转换模型 | MIT | Microsoft ONNX Runtime 1.19.2 Android 包（JNI 库重命名为 `libort119.so` 以与 sherpa-onnx 自带的 ONNX Runtime 区分） |
| [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) `app/libs/sherpa-onnx.aar` | 离线神经语音合成（TTS） | Apache-2.0 | 内置 `libsherpa-onnx-*.so` 及其自带的 `libonnxruntime.so` |
| [RVC（Retrieval-based Voice Conversion）](https://github.com/RVC-Project/Retrieval-based-Voice-Conversion-WebUI) 生态的 HuBERT / FCPE 特征模型 `app/src/main/assets/rvc/hubert.onnx`、`fcpe.onnx` | 本地 RVC v2 推理所需的特征提取 | 跟随原项目（RVC 主项目为 MIT；HuBERT、FCPE 原始模型归各自作者） | 由 RVC 社区发布的 ONNX 导出模型；仅用于本机特征提取，不上传声音 |
| sherpa-onnx 官方中文 VITS 语音模型 `app/src/main/assets/tts/xiaoya/`（「晓雅 · 女声」，`zh_CN-xiao_ya-medium.onnx`） | 离线神经语音合成 | Apache-2.0（sherpa-onnx 预训练模型） | 模型卡、词表与 FST 文件随 sherpa-onnx 模型包提供 |
| sherpa-onnx 官方中文 VITS 语音模型 `app/src/main/assets/tts/chaowen/`（「朝闻 · 男声」，`zh_CN-chaowen-medium.onnx`） | 离线神经语音合成 | Apache-2.0（sherpa-onnx 预训练模型） | 同上 |
| 内置环境音乐 `app/src/main/res/raw/m1.ogg`–`m5.ogg`（《长夜将尽》《灰塔》《雪线》《诀别之后》《归途无人》） | 对话背景音乐（可关闭、可换用自己的音乐） | 项目自有 / 随应用分发 | 文件内未标注第三方来源；如权利人认为涉及自身权益，请通过下方邮箱联系，我们会核实后移除或补充署名 |
| [Kotlin stdlib](https://kotlinlang.org/) `org.jetbrains.kotlin:kotlin-stdlib:1.9.22` | 运行时依赖（sherpa-onnx 等库需要） | Apache-2.0 | 通过 Gradle 依赖引入 |
| Android Open Source Project（Android SDK API 24–34） | 平台 API | Apache-2.0 | 编译与运行依赖 |
| JUnit 4、[Robolectric](https://robolectric.org/) | 仅单元测试使用，不进入 APK | EPL-1.0 / MIT | `testImplementation` |

## 外部服务（不随应用分发）

- **GitHub API**：启动时访问 `https://api.github.com/repos/UsernameFirstDiverApkProject/Kite/releases/latest` 检查是否有新版本；不发送任何设备标识或聊天内容。下载安装包时访问 GitHub Releases。
- **你自行配置的模型接口**（默认 DeepSeek 公共接口）：对话内容由你决定是否发送。
- **第三方免费线路 / 在线语音 · 百度（fanyi.baidu.com）**：仅在对应功能开启时才会收到你的文本，详见应用内《隐私政策》。

## 说明

- 本说明不改变任何第三方组件原本的许可条款；二次分发或商用前请自行核对每个组件的原始许可证文本。
- 若你是上述模型 / 素材的权利人并认为分发方式不当，可通过 `2709707859@qq.com` 联系，我们会尽快核实处理。
