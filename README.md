# 🐼 PocketPet · 离线电子宠物

一个完全跑在手机本地的离线电子宠物 APK。**数据不出设备，断网可用，人格稳定，会记得你。**

> 它不是一个「能聊天的 AI」，而是一只住在你手机里的宠物。
> 人格一旦设定就不漂移，记忆和心情随互动演化——它一直是它。

---

## 为什么做这个

端侧 7B 模型的价值不在「答得比云端对」，而在**人格质量**：1.5B/3B 聊几句就出戏、人设漂移、开始复读；7B 能稳住一个「性格」几十轮。这恰好是电子宠物的命门——宠物「性格变了」，就不再是那只宠物了。

而电子宠物是**事件驱动**的：平时模型休眠零功耗，你戳它才短暂推理。所以 7B 的发热耗电问题从根上不存在——权重躺在内存里，睡着时不耗电。

**评判标准从「推理效率」换成「人格质量」，7B 就从「性能过剩」变成「刚刚好」。**

---

## 特性

- 🧠 **完全离线**：模型下载一次后，飞行模式也能聊
- 🇨🇳 **国内镜像**：默认走 ModelScope 国内源，失败依次回退 hf-mirror、HuggingFace，带断点续传 + SHA256 校验
- 🐼 **多只宠物**：小竹（熊猫）、阿呆（robot）、小墨（猫），形象与人格各自独立
- 🎭 **人格可配置**：主人人设 / 宠物人设 / 长期记忆都能在设定页编辑，随时重设不漂移
- 💾 **对话持久化**：聊天记录按宠物隔离保存（最近 100 条），切换宠物不串台
- ⏹ **可随时打断**：生成中输入框仍可用，发送键变停止键，不想听直接掐断
- 🔒 **零数据外传**：对话、记忆全在 app 私有目录，没有网络上报
- ⚡ **ARM 原生**：集成 llama.cpp，arm64-v8a 原生编译，针对麒麟/骁龙优化
- 📦 **一个 APK 两个模型**：1.5B / 7B 运行时切换，升级 App 不用重新下载模型

---

## 技术架构

```
┌─────────────────────────────────────┐
│  UI (传统 View + RecyclerView)       │
│  宠物形象 / 对话气泡 / 流式输出 / 停止 │
└──────────────┬──────────────────────┘
               │
┌──────────────▼──────────────────────┐
│  人格 & 记忆层                        │
│  Persona.systemPrompt(owner, mem)    │
│  OwnerStore / MemoryStore / ChatStore│
│  按 petId 独立存档，本地 JSON 持久化    │
└──────────────┬──────────────────────┘
               │
┌──────────────▼──────────────────────┐
│  推理引擎 (lib/ = Arm AI Chat binding)│
│  loadModel(幂等) → setSystemPrompt(可重设)│
│  sendUserPrompt → Flow<String> 流式   │
└──────────────┬──────────────────────┘
               │
┌──────────────▼──────────────────────┐
│  llama.cpp (JNI)                     │
│  GGUF Q4_K_M · arm64-v8a             │
│  重复惩罚 / KV cache shift / stop 控制 │
└─────────────────────────────────────┘
```

**关键设计：人格用 system prompt，记忆注入 prompt。**

人格设定注入 system prompt，设定后稳定；在设定页修改会重新调用 `setSystemPrompt()` 热更新，不需要重载模型。记忆（主人人设 + 长期记忆 + 近期对话）拼进每条 prompt 的上下文前缀。稳定的人格 + 流动的记忆 = 它一直是它，但记得你们聊过什么。

---

## 模型

同一个 APK 支持两个模型，在 App 内「模型选择」页随时切换，**切换/升级不重复下载**：

| 模型 | 文件 | 大小 | 适用 |
|------|------|------|------|
| **Qwen2.5 1.5B**（默认） | `qwen2.5-1.5b-instruct-q4_k_m.gguf` | ~1.1 GB | 加载十几秒，聊天灵敏，大多数手机 |
| **Qwen2.5 7B** | `Qwen2.5-7B-Instruct-Q4_K_M.gguf` | ~4.7 GB |  flagship 完整版，需 6GB+ 内存，首次加载 1-3 分钟 |

配置集中在 `model/ModelProfile.kt`（`ModelCatalog`）：每个模型自带文件名、SHA256、下载源列表，可直接增删模型。

### 国内镜像（已内置）

源顺序为 **ModelScope → hf-mirror → HuggingFace**。下载器先用 Range 请求探测可达性，失败即切换下一个源；支持断点续传（换源后仍从已下载位置继续）和 SHA256 校验，校验失败的脏分片会自动删除重下。

```kotlin
urls = listOf(
    "https://modelscope.cn/models/.../resolve/main/xxx.gguf",
    "https://hf-mirror.com/.../resolve/main/xxx.gguf",
    "https://huggingface.co/.../resolve/main/xxx.gguf",
)
```

> **关于 Xet CDN**：HuggingFace 会把下载 302 跳转到 `cas-bridge.xethub.hf.co`。国内部分网络可直连；若某个源卡在跳转后不动，下载器会超时并自动切换。

**完全零网络的用法**：用 `adb push` 把 GGUF 放进 app 的 `files/models/` 目录，文件名与上表一致，即可跳过下载。

---

## 从源码构建

需要 Android SDK 35 + NDK 27.2.12479018 + CMake 3.31.6：

```bash
git clone https://github.com/你的账号/PocketPet.git
cd PocketPet
./gradlew assembleDebug
# APK 在 app/build/outputs/apk/debug/
```

首次构建会**联网下载 llama.cpp 源码**（约 39MB，仅构建时需要；装到手机后完全离线）。就像 `pip install` 一样，依赖在 `lib/src/main/cpp/CMakeLists.txt` 里用 **CMake FetchContent** 声明，并锁定版本 + SHA256 校验：

```cmake
FetchContent_Declare(
    llama_cpp
    URL      https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/v1.1.1
    URL_HASH SHA256=fc070bab744397dba8bff7caf1b14346ff6305418da6a456ac5b74e293e4ed7b
)
```

- 不把上游源码 vendor 进仓库——仓库只有本项目自己的代码，干净、可审计。
- 版本锁死在 `v1.1.1`（commit `1579b02`），API 与 JNI 层 `ai_chat.cpp` 精确匹配；SHA256 保证下载内容不被篡改。
- **完全离线构建**：把解压好的 llama.cpp v1.1.1 放到任意目录，构建时设 `POCKETPET_LLAMA_SRC=/path/to/llama.cpp-1.1.1`，CMake 会直接用本地源码，跳过下载。

> **关于 KleidiAI**：上游示例默认开启 Arm KleidiAI 加速（需从 GitHub 拉预编译库），本仓库关闭该选项，使用 llama.cpp 纯 CPU 后端（仍为 arm64 原生），功能完整、速度略慢。能访问 GitHub 的环境可在 `lib/src/main/cpp/CMakeLists.txt` 把 `GGML_CPU_KLEIDIAI` 改回 `ON`、`lib/build.gradle.kts` 把 `GGML_CPU_ALL_VARIANTS` 改回 `ON` 以启用加速。

---

## 定制你的宠物

三只宠物（小竹 / 阿呆 / 小墨）的设定在 `pet/PetProfile.kt`、`pet/Persona.kt`。也可以在 App 设定页直接编辑并保存：

```kotlin
Persona(
    name = "小竹",
    species = "一只住在手机里的小熊猫",
    traits = listOf("好奇", "有点傲娇", "对主人很依赖"),
    speakingStyle = "说话简短、有温度，偶尔冒出一句俏皮话"
)
```

设定页可编辑：主人人设、宠物人设、长期记忆。保存后热更新 system prompt，无需重载模型。聊天记录按宠物隔离存 `chat_<id>.json`，人格存各自 JSON，都在 app 私有目录。

---

## 许可证

MIT。包含上游组件：

- **llama.cpp** (MIT) — The ggml authors
- **Arm AI Chat binding** — Arm CT-ML/CE-ML/STE 团队
- **Qwen2.5** 模型权重 — 运行时下载，Apache 2.0

详见 [NOTICE](NOTICE) 与 [LICENSE](LICENSE)。

---

## 设计手记

这个项目是一次思想实验的落地：当一个 agent 完全跑在设备本地，前面所有关于「桥接、跳转、隧道、数据外传」的问题会一起消失。约束不是技术做不到，而是某些东西不愿配合——把大脑搬进手机，边界就清清楚楚了。

评判标准也跟着变了：聊天助手看「推理效率」，电子宠物看「人格质量」。放下了实时性和云端智能，换来的是零攻击面和完全私密。
