# 贡献指南

欢迎给小竹添新性格、新能力。

## 开发环境

- Android Studio（或命令行：SDK 35 + NDK 27.2 + CMake 3.31.6）
- Kotlin 2.0+ / AGP 8.5+
- 一台 arm64-v8a 的安卓机（真机体验远好于模拟器，因为要跑 NPU/CPU 推理）

## 构建

```bash
git clone --recursive <repo-url>
cd PocketPet
./gradlew assembleDebug
```

## 想改什么

| 想法 | 改哪里 |
|------|--------|
| 换宠物性格 / 说话风格 | `app/.../pet/Persona.kt` |
| 换模型（3B / 7B / 其他） | `MainActivity.kt` 的 `MODEL_FILE` / `MODEL_URL` |
| 加新记忆规则 | `Persona.updateAfterChat()` |
| 调主动唤醒频率 | `MainActivity.scheduleGentleWakeup()` |
| 优化推理速度 | `lib/` 的 CMake 参数 / `ai_chat.cpp` 线程数 |

## 原则

1. **数据不出设备** —— 任何新功能都不能偷偷上传对话或记忆
2. **人格稳定** —— system prompt 一次设定，不被对话改写
3. **事件驱动** —— 不搞后台常驻推理，模型只在被唤醒时活动

## 提交

PR 请说明改了什么、为什么。如果想加需要联网的功能，请单独开 issue 讨论——离线是这个项目的底线。
