package com.pocketpet.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.pocketpet.app.pet.MemoryStore
import com.pocketpet.app.pet.OwnerProfile
import com.pocketpet.app.pet.OwnerStore
import com.pocketpet.app.pet.PersonaStore

/**
 * 设定页：主人人设 / 宠物人设 / 长期记忆。
 * 三者都进 system prompt，保存后由 MainActivity 重设人格立即生效。
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var ownerStore: OwnerStore
    private lateinit var memoryStore: MemoryStore
    private lateinit var personaStore: PersonaStore
    private lateinit var petId: String

    private val ownerFields = mutableMapOf<String, EditText>()
    private val petFields = mutableMapOf<String, EditText>()
    private val memoryRows = mutableListOf<EditText>()
    private lateinit var memoryContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        ownerStore = OwnerStore(this)
        memoryStore = MemoryStore(this)
        personaStore = PersonaStore(this)
        petId = intent.getStringExtra(EXTRA_PET_ID) ?: personaStore.selectedPetId()

        val container = findViewById<LinearLayout>(R.id.settings_container)
        val owner = ownerStore.load()
        val persona = personaStore.load(petId)
        val memories = memoryStore.load()

        // ── 主人人设 ──
        container.addView(sectionTitle("主人人设", "让宠物知道你是谁、怎么称呼你"))
        ownerFields[KEY_OWNER_TITLE] = addLabeledInput("怎么称呼你", owner.title, "主人 / 一哥 / 哥哥…")
        ownerFields[KEY_OWNER_NAME] = addLabeledInput("你的名字（选填）", owner.name, "名字")
        ownerFields[KEY_OWNER_IDENTITY] = addLabeledInput("身份 / 职业", owner.identity, "如：软件工程师，喜欢哲学和物理")
        ownerFields[KEY_OWNER_PREFS] = addLabeledInput("喜好与习惯", owner.preferences, "如：早起散步，爱喝手冲")
        ownerFields[KEY_OWNER_NOTES] = addLabeledInput("其他想让它知道的", owner.notes, "任何补充…")

        // ── 宠物人设 ──
        container.addView(sectionTitle("「${persona.name}」的人设", "改完保存立即生效"))
        petFields[KEY_PET_NAME] = addLabeledInput("名字", persona.name, "它的名字")
        petFields[KEY_PET_TRAITS] = addLabeledInput("性格（顿号分隔）", persona.traits.joinToString("、"), "呆、认真、爱数数")
        petFields[KEY_PET_STYLE] = addLabeledInput("说话风格", persona.speakingStyle, "怎么说话")

        // ── 长期记忆 ──
        container.addView(sectionTitle("长期记忆", "明确写下的重要事实，三只宠物都记得"))
        memoryContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container.addView(memoryContainer)
        if (memories.isEmpty()) {
            addMemoryRow("")
        } else {
            memories.forEach { addMemoryRow(it) }
        }
        val addBtn = Button(this).apply {
            text = "＋ 添加一条"
            setTextColor(resources.getColor(R.color.bamboo_deep, null))
            background = null
            gravity = Gravity.START
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 4 }
            setOnClickListener { addMemoryRow("") }
        }
        container.addView(addBtn)

        findViewById<TextView>(R.id.settings_close).setOnClickListener { finish() }
        findViewById<TextView>(R.id.settings_save).setOnClickListener { save() }
    }

    private fun addMemoryRow(text: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 8 }
        }
        val edit = EditText(this).apply {
            setText(text)
            hint = "如：我在写路径积分系列长文"
            background = resources.getDrawable(R.drawable.bg_input, null)
            setTextColor(resources.getColor(R.color.ink, null))
            setHintTextColor(resources.getColor(R.color.ink_faint, null))
            textSize = 14f
            setPadding(18, 12, 18, 12)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val del = TextView(this).apply {
            setText("✕")
            textSize = 18f
            setTextColor(resources.getColor(R.color.cinnabar, null))
            setPadding(24, 12, 4, 12)
            setOnClickListener { memoryContainer.removeView(row); memoryRows.remove(edit) }
        }
        row.addView(edit)
        row.addView(del)
        memoryContainer.addView(row)
        memoryRows.add(edit)
    }

    private fun save() {
        // 主人人设
        val owner = OwnerProfile(
            title = ownerFields[KEY_OWNER_TITLE]?.text?.toString()?.trim()?.ifBlank { "主人" } ?: "主人",
            name = ownerFields[KEY_OWNER_NAME]?.text?.toString()?.trim() ?: "",
            identity = ownerFields[KEY_OWNER_IDENTITY]?.text?.toString()?.trim() ?: "",
            preferences = ownerFields[KEY_OWNER_PREFS]?.text?.toString()?.trim() ?: "",
            notes = ownerFields[KEY_OWNER_NOTES]?.text?.toString()?.trim() ?: "",
        )
        ownerStore.save(owner)

        // 宠物人设：只改身份相关的可变字段，profile 的出厂 id/头像不动
        val persona = personaStore.load(petId)
        persona.name = petFields[KEY_PET_NAME]?.text?.toString()?.trim()?.ifBlank { persona.name } ?: persona.name
        val traitsText = petFields[KEY_PET_TRAITS]?.text?.toString()?.trim().orEmpty()
        if (traitsText.isNotBlank()) {
            persona.traits = traitsText.split("、", ",").map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        }
        persona.speakingStyle = petFields[KEY_PET_STYLE]?.text?.toString()?.trim()?.ifBlank { persona.speakingStyle } ?: persona.speakingStyle
        personaStore.save(persona)

        // 长期记忆
        memoryStore.save(memoryRows.map { it.text.toString().trim() })

        Toast.makeText(this, "已保存，正在重设人格…", Toast.LENGTH_SHORT).show()
        setResult(RESULT_OK)
        finish()
    }

    companion object {
        const val EXTRA_PET_ID = "pet_id"
        private const val KEY_OWNER_TITLE = "owner_title"
        private const val KEY_OWNER_NAME = "owner_name"
        private const val KEY_OWNER_IDENTITY = "owner_identity"
        private const val KEY_OWNER_PREFS = "owner_prefs"
        private const val KEY_OWNER_NOTES = "owner_notes"
        private const val KEY_PET_NAME = "pet_name"
        private const val KEY_PET_TRAITS = "pet_traits"
        private const val KEY_PET_STYLE = "pet_style"

        fun open(context: Context, petId: String) =
            Intent(context, SettingsActivity::class.java).putExtra(EXTRA_PET_ID, petId)
    }
}

/** 小标题 */
private fun SettingsActivity.sectionTitle(title: String, subtitle: String): TextView =
    TextView(this).apply {
        text = "$title\n$subtitle"
        textSize = 14f
        setTextColor(resources.getColor(R.color.bamboo_deep, null))
        setPadding(0, 18, 0, 10)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

/** 带标签的输入框，返回输入框本身 */
private fun SettingsActivity.addLabeledInput(
    label: String,
    value: String,
    hint: String,
): EditText {
    val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    root.addView(TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(resources.getColor(R.color.ink_soft, null))
        setPadding(0, 0, 0, 6)
    })
    val edit = EditText(this).apply {
        setText(value)
        this.hint = hint
        background = resources.getDrawable(R.drawable.bg_input, null)
        setTextColor(resources.getColor(R.color.ink, null))
        setHintTextColor(resources.getColor(R.color.ink_faint, null))
        textSize = 14f
        setPadding(18, 14, 18, 14)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 12 }
    }
    root.addView(edit)
    (findViewById<LinearLayout>(R.id.settings_container)).addView(root)
    return edit
}
