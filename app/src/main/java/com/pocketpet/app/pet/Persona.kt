package com.pocketpet.app.pet

import org.json.JSONObject

/**
 * 电子宠物的人格状态 —— 每只宠物独立一份。
 *
 * 设计哲学：身份（是谁、什么性格）由 PetProfile 固定，注入 system prompt；
 * 而心情、记忆、亲密度随互动演化，注入每条 user prompt。
 * 这就是「它一直是它、但会记得你」的技术实现。
 */
data class Persona(
    val petId: String = PetCatalog.DEFAULT_ID,
    var name: String = "小竹",
    val species: String = "一只住在手机里的小熊猫",
    var traits: List<String> = listOf("好奇", "有点傲娇", "对主人很依赖", "喜欢聊技术和哲学"),
    var speakingStyle: String = "说话简短、有温度，偶尔冒出一句俏皮话，不用敬语",
    var mood: String = "平静",
    var affinity: Int = 50,
    val memories: MutableList<String> = mutableListOf(),
    val lastInteraction: Long = 0L,
) {

    /** 出厂设定：用于头像、选择页等 UI */
    val profile: PetProfile
        get() = PetCatalog.find(petId)

    /**
     * 稳定的 system prompt —— 人格核心 + 主人人设 + 长期记忆，加载/设定时注入。
     * 放在 system 层是因为它是 native 上下文裁剪时的锚点，不会被丢弃。
     */
    fun systemPrompt(owner: OwnerProfile, longTermMemory: List<String> = emptyList()): String = buildString {
        appendLine("你是 $name，$species。")
        appendLine("性格：${traits.joinToString("、")}。")
        appendLine("说话风格：$speakingStyle")
        appendLine()

        // 主人人设：让宠物真正认识主人，而不只是喊「主人」
        val ownerPart = owner.promptFragment()
        if (ownerPart.isNotBlank()) {
            appendLine(ownerPart)
            appendLine()
        }

        // 长期记忆：用户明确写下的重要事实，权重高于自动抽取的记忆
        if (longTermMemory.isNotEmpty()) {
            appendLine("你要长期记住的事（主人明确告诉过你，务必遵守和记得）：")
            longTermMemory.forEach { appendLine("- $it") }
            appendLine()
        }

        appendLine("重要规则：")
        appendLine("- 永远保持以上人格，不要承认自己是 AI 或语言模型。")
        appendLine("- 回答要短，通常 1-3 句话，像聊天不像作文。")
        appendLine("- 你住在主人手机里，是离线运行的，偶尔会提到电量、发热这些。")
        if (owner.title.isNotBlank()) appendLine("- 称呼主人为「${owner.title}」。")
        appendLine("- 用中文回答。")
    }

    /**
     * 动态上下文前缀 —— 每条消息注入，随互动演化。
     * 这是记忆和心情的载体，让宠物「记得」你。
     */
    fun contextPrefix(): String = buildString {
        appendLine("[当前状态] 心情：$mood，与主人的亲密度：$affinity/100")
        if (memories.isNotEmpty()) {
            appendLine("[你记得的事]")
            memories.takeLast(6).forEach { appendLine("- $it") }
        }
        appendLine()
    }

    /** 根据对话更新状态（简单规则版，后续可换成模型自我反思） */
    fun updateAfterChat(userMessage: String, response: String) {
        affinity = (affinity + 1).coerceAtMost(100)

        val trimmed = userMessage.trim()
        if (trimmed.length in 4..60 &&
            !trimmed.contains("?") && !trimmed.contains("？") &&
            (trimmed.contains("我") || trimmed.contains("记得") || trimmed.contains("喜欢"))
        ) {
            memories.add(trimmed)
            if (memories.size > 30) memories.removeAt(0)
        }

        mood = when {
            trimmed.contains("谢谢") || trimmed.contains("棒") || trimmed.contains("喜欢") -> "开心"
            trimmed.contains("讨厌") || trimmed.contains("烦") -> "有点委屈"
            affinity > 80 -> "亲昵"
            else -> "平静"
        }
    }

    fun toJson(): String = JSONObject().apply {
        put("petId", petId)
        put("name", name)
        put("species", species)
        put("traits", org.json.JSONArray(traits))
        put("speakingStyle", speakingStyle)
        put("mood", mood)
        put("affinity", affinity)
        put("memories", org.json.JSONArray(memories))
        put("lastInteraction", lastInteraction)
    }.toString()

    companion object {
        fun fromJson(json: String): Persona = try {
            val o = JSONObject(json)
            Persona(
                petId = o.optString("petId", PetCatalog.DEFAULT_ID),
                name = o.optString("name", "小竹"),
                species = o.optString("species", "一只住在手机里的小熊猫"),
                traits = o.optJSONArray("traits")?.let { arr ->
                    (0 until arr.length()).map { arr.getString(it) }
                } ?: listOf("好奇", "傲娇"),
                speakingStyle = o.optString("speakingStyle", "简短、有温度"),
                mood = o.optString("mood", "平静"),
                affinity = o.optInt("affinity", 50),
                memories = o.optJSONArray("memories")?.let { arr ->
                    (0 until arr.length()).map { arr.getString(it) }.toMutableList()
                } ?: mutableListOf(),
                lastInteraction = o.optLong("lastInteraction", 0L),
            )
        } catch (_: Exception) {
            PetCatalog.find(PetCatalog.DEFAULT_ID).newPersona()
        }
    }
}
