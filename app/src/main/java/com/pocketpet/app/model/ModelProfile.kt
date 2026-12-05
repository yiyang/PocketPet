package com.pocketpet.app.model

/**
 * 一个可选模型的「出厂设定」。
 * 同一套 App 支持多个模型，运行时切换——不需要打多个 APK。
 */
data class ModelProfile(
    val id: String,
    val name: String,          // 显示名，如 "Qwen2.5 1.5B"
    val shortName: String,     // 短标，如 "1.5B"
    val sizeText: String,      // 下载大小说明
    val desc: String,          // 一句话说明适用场景
    val fileName: String,
    val sha256: String,
    val urls: List<String>,
)

object ModelCatalog {
    const val DEFAULT_ID = "qwen1.5b"

    private val SMALL = ModelProfile(
        id = "qwen1.5b",
        name = "Qwen2.5 1.5B",
        shortName = "1.5B",
        sizeText = "模型 1.1 GB · 加载快、省内存",
        desc = "先试这个。十几秒加载完，聊天更灵敏，适合大多数手机。",
        fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
        sha256 = "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
        urls = listOf(
            "https://modelscope.cn/models/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            "https://hf-mirror.com/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
        ),
    )

    private val LARGE = ModelProfile(
        id = "qwen7b",
        name = "Qwen2.5 7B",
        shortName = "7B",
        sizeText = "模型 4.7 GB · 更强更聪明",
        desc = "旗舰完整版。答案质量更高，但需 6 GB 以上内存、首次加载约 1-3 分钟。",
        fileName = "Qwen2.5-7B-Instruct-Q4_K_M.gguf",
        sha256 = "65b8fcd92af6b4fefa935c625d1ac27ea29dcb6ee14589c55a8f115ceaaa1423",
        urls = listOf(
            "https://modelscope.cn/models/bartowski/Qwen2.5-7B-Instruct-GGUF/resolve/main/Qwen2.5-7B-Instruct-Q4_K_M.gguf",
            "https://hf-mirror.com/bartowski/Qwen2.5-7B-Instruct-GGUF/resolve/main/Qwen2.5-7B-Instruct-Q4_K_M.gguf",
            "https://huggingface.co/bartowski/Qwen2.5-7B-Instruct-GGUF/resolve/main/Qwen2.5-7B-Instruct-Q4_K_M.gguf",
        ),
    )

    val all: List<ModelProfile> = listOf(SMALL, LARGE)

    fun find(id: String): ModelProfile = all.firstOrNull { it.id == id } ?: SMALL
}
