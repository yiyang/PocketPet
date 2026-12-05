package com.pocketpet.app.pet

import android.content.Context
import com.pocketpet.app.Message
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 聊天记录的本地持久化 —— 与人格存档平行，每只宠物一份独立记录。
 * 存 app 私有目录，不联网、不外传。
 *
 * 只保留最近 [MAX_MESSAGES] 条：既让「重新打开还能看到上次聊到哪」，
 * 又不让记录无限膨胀占满手机（4.7GB 模型已经很占空间了）。
 */
class ChatStore(private val context: Context) {

    private fun chatFile(petId: String) = File(context.filesDir, "chat_$petId.json")

    /** 加载指定宠物的聊天记录；没有则返回空 */
    fun load(petId: String): MutableList<Message> {
        val file = chatFile(petId)
        if (!file.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { Message.fromJson(arr.getJSONObject(it)) }.toMutableList()
        } catch (e: Exception) {
            // 记录损坏就当没有，绝不让坏文件把启动搞崩
            mutableListOf()
        }
    }

    /** 保存聊天记录，超出上限只留最近一段 */
    fun save(petId: String, messages: List<Message>) {
        try {
            val kept = if (messages.size > MAX_MESSAGES) messages.takeLast(MAX_MESSAGES) else messages
            val arr = JSONArray()
            kept.forEach { arr.put(JSONObject(it.toJson())) }
            chatFile(petId).writeText(arr.toString())
        } catch (e: Exception) {
            // 存失败不影响聊天
        }
    }

    companion object {
        private const val MAX_MESSAGES = 100
    }
}
