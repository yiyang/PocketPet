package com.pocketpet.app.pet

import android.content.Context
import org.json.JSONArray
import java.io.File

/**
 * 长期记忆 —— 全局共享，用户手动维护的重要事实。
 *
 * 与 Persona.memories（自动抽取、按宠物独立）不同：
 * 这里的每条都是用户明确写下的，权重更高，注入 system prompt 的稳定锚点，
 * 不会被上下文裁剪丢弃，三只宠物都知道。
 */
class MemoryStore(private val context: Context) {

    private val file: File get() = File(context.filesDir, "long_term_memory.json")

    fun load(): MutableList<String> {
        if (!file.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getString(it) }.toMutableList()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun save(items: List<String>) {
        try {
            val arr = JSONArray()
            items.filter { it.isNotBlank() }.take(MAX).forEach { arr.put(it) }
            file.writeText(arr.toString())
        } catch (_: Exception) {
            // 存失败不影响使用
        }
    }

    companion object {
        const val MAX = 40
    }
}
