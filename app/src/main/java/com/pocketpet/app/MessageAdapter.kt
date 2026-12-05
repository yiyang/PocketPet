package com.pocketpet.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class Message(
    val id: String,
    val content: String,
    val isUser: Boolean
) {
    fun toJson() = org.json.JSONObject().apply {
        put("id", id)
        put("content", content)
        put("isUser", isUser)
    }.toString()

    companion object {
        fun fromJson(json: org.json.JSONObject) = Message(
            id = json.optString("id", java.util.UUID.randomUUID().toString()),
            content = json.optString("content", ""),
            isUser = json.optBoolean("isUser", false),
        )
    }
}

class MessageAdapter(
    private val messages: List<Message>,
    private var avatarRes: Int = R.drawable.ic_panda,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val VIEW_TYPE_USER = 1
        private const val VIEW_TYPE_ASSISTANT = 2
    }

    /** 切换宠物时更新所有助手气泡的头像 */
    fun setAvatar(resId: Int) {
        if (avatarRes != resId) {
            avatarRes = resId
            notifyDataSetChanged()
        }
    }

    override fun getItemViewType(position: Int): Int {
        return if (messages[position].isUser) VIEW_TYPE_USER else VIEW_TYPE_ASSISTANT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val layoutInflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_USER) {
            val view = layoutInflater.inflate(R.layout.item_message_user, parent, false)
            UserMessageViewHolder(view)
        } else {
            val view = layoutInflater.inflate(R.layout.item_message_assistant, parent, false)
            AssistantMessageViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = messages[position]
        when (holder) {
            is AssistantMessageViewHolder -> {
                holder.itemView.findViewById<ImageView>(R.id.msg_avatar)
                    .setImageResource(avatarRes)
                holder.itemView.findViewById<TextView>(R.id.msg_content).text = message.content
            }
            is UserMessageViewHolder -> {
                holder.itemView.findViewById<TextView>(R.id.msg_content).text = message.content
            }
        }
    }

    override fun getItemCount(): Int = messages.size

    class UserMessageViewHolder(view: View) : RecyclerView.ViewHolder(view)
    class AssistantMessageViewHolder(view: View) : RecyclerView.ViewHolder(view)
}
