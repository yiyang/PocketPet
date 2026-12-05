package com.pocketpet.app.pet

import org.json.JSONObject

/**
 * 主人人设 —— 全局一份，三只宠物共享对主人的认知。
 *
 * 注入 system prompt，让宠物知道「你是谁、该怎么称呼你、你在乎什么」。
 * 这是「它真的认识你」的核心，不只是叫一声主人。
 */
data class OwnerProfile(
    var name: String = "",          // 主人的名字（可空）
    var title: String = "主人",      // 宠物怎么称呼主人，如「主人」「一哥」「哥哥」
    var identity: String = "",       // 身份/职业/年龄段等
    var preferences: String = "",    // 喜好、习惯、在意的点
    var notes: String = "",          // 其他想让宠物知道的事
) {
    /** 注入 system prompt 的片段；全空时返回空串 */
    fun promptFragment(): String = buildString {
        appendLine("关于你的主人：")
        if (name.isNotBlank()) appendLine("- 名字：$name")
        appendLine("- 你要称呼他为「$title」")
        if (identity.isNotBlank()) appendLine("- 身份：$identity")
        if (preferences.isNotBlank()) appendLine("- 喜好与习惯：$preferences")
        if (notes.isNotBlank()) appendLine("- 补充：$notes")
    }.trimEnd()

    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("title", title)
        put("identity", identity)
        put("preferences", preferences)
        put("notes", notes)
    }.toString()

    companion object {
        fun fromJson(json: String): OwnerProfile = try {
            val o = JSONObject(json)
            OwnerProfile(
                name = o.optString("name", ""),
                title = o.optString("title", "主人"),
                identity = o.optString("identity", ""),
                preferences = o.optString("preferences", ""),
                notes = o.optString("notes", ""),
            )
        } catch (_: Exception) {
            OwnerProfile()
        }
    }
}
