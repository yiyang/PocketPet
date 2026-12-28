package com.pocketpet.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import com.pocketpet.app.model.ModelCatalog
import com.pocketpet.app.model.ModelDownloader
import com.pocketpet.app.model.ModelProfile
import com.pocketpet.app.model.ModelStore
import com.pocketpet.app.pet.ChatStore
import com.pocketpet.app.pet.MemoryStore
import com.pocketpet.app.pet.OwnerProfile
import com.pocketpet.app.pet.OwnerStore
import com.pocketpet.app.pet.Persona
import com.pocketpet.app.pet.PersonaStore
import com.pocketpet.app.receiver.PetAlarmReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var engine: InferenceEngine
    private lateinit var personaStore: PersonaStore
    private lateinit var persona: Persona
    private lateinit var chatStore: ChatStore
    private lateinit var ownerStore: OwnerStore
    private lateinit var memoryStore: MemoryStore
    private lateinit var modelStore: ModelStore
    private lateinit var model: ModelProfile        // 当前选中的模型，运行时可切换
    private lateinit var downloader: ModelDownloader

    private lateinit var messagesRv: RecyclerView
    private lateinit var userInput: EditText
    private lateinit var fab: ImageButton
    private lateinit var progressTv: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var progressArea: View
    private lateinit var petStatusTv: TextView
    private lateinit var modelBadge: TextView
    private lateinit var petAvatarIv: ImageView

    private val messages = mutableListOf<Message>()
    private val adapter = MessageAdapter(messages)
    private val lastReply = StringBuilder()
    private var generationJob: Job? = null
    private var modelReady = false
    private var isBusy = false   // 正在下载/加载模型，此时禁止切换模型

    /** 选择/切换宠物：拿到 id 后重建人格与会话 */
    private val petPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val petId = result.data?.getStringExtra(PetPickerActivity.EXTRA_PET_ID) ?: return@registerForActivityResult
        if (petId != persona.petId) switchPet(petId)
    }

    /** 设定页：改完人设/主人/长期记忆后重设人格与刷新显示 */
    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        persona = personaStore.load(persona.petId)   // 重新载入改动后的人设
        refreshStatus()
        reapplySystemPrompt()
    }

    /** 选择/切换模型：拿到 id 后卸载旧模型、加载新模型 */
    private val modelPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val modelId = result.data?.getStringExtra(ModelPickerActivity.EXTRA_MODEL_ID) ?: return@registerForActivityResult
        if (modelId != model.id) switchModel(modelId)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        messagesRv = findViewById(R.id.messages)
        userInput = findViewById(R.id.user_input)
        fab = findViewById(R.id.fab)
        progressTv = findViewById(R.id.progress_tv)
        progressBar = findViewById(R.id.progress_bar)
        progressArea = findViewById(R.id.progress_area)
        petStatusTv = findViewById(R.id.pet_status)
        modelBadge = findViewById(R.id.model_badge)
        petAvatarIv = findViewById(R.id.pet_avatar)

        messagesRv.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        messagesRv.adapter = adapter

        personaStore = PersonaStore(this)
        persona = personaStore.load()
        chatStore = ChatStore(this)
        ownerStore = OwnerStore(this)
        memoryStore = MemoryStore(this)
        modelStore = ModelStore(this)
        model = modelStore.current()
        downloader = ModelDownloader(this)
        refreshStatus()
        refreshModelBadge()

        // 恢复这只宠物的聊天记录；只有从没聊过才播开场白
        val saved = chatStore.load(persona.petId)
        if (saved.isNotEmpty()) {
            messages.addAll(saved)
            adapter.notifyDataSetChanged()
            messagesRv.scrollToPosition(messages.size - 1)
        } else {
            addPetMessage(persona.profile.greeting)
        }

        fab.setOnClickListener {
            when {
                // 生成中：这一键变「停止」，可随时打断「滴滴滴」没完没了
                generationJob?.isActive == true -> generationJob?.cancel()
                modelReady -> sendMessage()
                else -> prepareModel()
            }
        }
        petAvatarIv.setOnClickListener {
            petPickerLauncher.launch(PetPickerActivity.open(this, persona.petId))
        }
        // 点名字/状态进入设定页：主人人设、宠物人设、长期记忆
        val openSettings = {
            settingsLauncher.launch(SettingsActivity.open(this, persona.petId))
        }
        findViewById<TextView>(R.id.pet_name).setOnClickListener { openSettings() }
        petStatusTv.setOnClickListener { openSettings() }
        // 点「在线/离线」徽章切换模型（大脑）
        modelBadge.setOnClickListener {
            if (isBusy) {
                Toast.makeText(this, "正在准备大脑，请稍候再换", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            modelPickerLauncher.launch(ModelPickerActivity.open(this, model.id))
        }

        lifecycleScope.launch(Dispatchers.Default) {
            engine = AiChat.getInferenceEngine(applicationContext)
            // 引擎是进程级单例：Activity 重建（旋转屏幕等）后模型可能仍常驻内存（ModelReady），
            // 但 Activity 自己的 modelReady 字段重建即归零。以引擎真实状态回填，避免误判离线、
            // 让切宠物/重建误走一遍下载校验+加载流程。
            val engineState = engine.state.first {
                it is InferenceEngine.State.ModelReady ||
                    it is InferenceEngine.State.Initialized ||
                    it is InferenceEngine.State.Error
            }
            val ready = engineState is InferenceEngine.State.ModelReady
            if (ready) {
                // 重建后重设当前人格（native 层会 reset 上下文再注入），保证仍是这只宠物
                engine.setSystemPrompt(currentSystemPrompt())
            }
            withContext(Dispatchers.Main) {
                modelReady = ready
                refreshModelBadge()
            }
        }

        scheduleGentleWakeup()
    }

    /** 首次使用：下载模型（唯一联网环节），之后永久离线 */
    private fun prepareModel() {
        isBusy = true
        fab.isEnabled = false
        showProgress("正在准备${model.shortName}大脑…", 0)
        // 始终走 download：它内部对「本地已有」和「新下载」都会做 SHA256 校验，
        // 坏文件自动删除重下——避免拿损坏的 GGUF 去 native 层导致卡死/崩溃
        lifecycleScope.launch {
            downloader.download(model.urls, model.fileName, model.sha256)
                .catch { e ->
                    isBusy = false
                    progressArea.visibility = View.VISIBLE
                    progressTv.text = "下载失败：${e.message}\n点右下角叶子重试"
                    fab.isEnabled = true
                }
                .collect { p ->
                    progressTv.text = when {
                        p.stage.contains("校验") -> "正在校验模型完整性…\n首次约需十几秒，请勿退出"
                        p.total > 0 -> "${p.stage} ${p.percent}% (${p.downloaded / 1024 / 1024}/${p.total / 1024 / 1024} MB)"
                        else -> p.stage
                    }
                    progressBar.isIndeterminate = p.stage.contains("校验")
                    progressBar.progress = p.percent
                    if (p.stage.contains("模型已就绪")) {
                        loadModel()
                    }
                }
        }
    }

    private fun loadModel() {
        isBusy = true
        fab.isEnabled = false
        // 加载大模型不报告细粒度进度：用不确定动画，避免满格进度条误导成"卡死"
        showIndeterminateProgress("正在唤醒${persona.name}…\n${model.shortName} 首次加载约需十几秒到几分钟")
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                engine.loadModel(downloader.modelFile(model.fileName).path)
                // 人格只在加载后设定一次——这就是"它一直是它"的技术保证
                engine.setSystemPrompt(currentSystemPrompt())
                withContext(Dispatchers.Main) {
                    modelReady = true
                    isBusy = false
                    progressBar.isIndeterminate = false
                    progressArea.visibility = View.GONE
                    userInput.isEnabled = true
                    fab.isEnabled = true          // 关键：加载完恢复发送按钮，否则它一直是禁用态、点击无响应
                    refreshModelBadge()
                    fab.setImageResource(R.drawable.ic_send)
                    addPetMessage("（伸了个懒腰）我醒啦～今天想聊什么？")
                }
            } catch (e: Exception) {
                Log.e(TAG, "loadModel failed", e)
                withContext(Dispatchers.Main) {
                    isBusy = false
                    progressTv.text = "加载失败：${e.message}\n点右下角叶子重试"
                    fab.isEnabled = true
                }
            }
        }
    }

    /** 徽章同时显示在线状态和当前模型名，点击可切换 */
    private fun refreshModelBadge() {
        if (modelReady) {
            modelBadge.text = "${model.shortName} · 在线"
            modelBadge.setTextColor(resources.getColor(R.color.bamboo_deep, null))
            modelBadge.setBackgroundResource(R.drawable.bg_badge_ready)
        } else {
            modelBadge.text = "${model.shortName} · 离线"
            modelBadge.setTextColor(resources.getColor(R.color.ink_soft, null))
            modelBadge.setBackgroundResource(R.drawable.bg_badge_idle)
        }
    }

    /** 组合当前人格 + 主人人设 + 长期记忆，得到完整的 system prompt */
    private fun currentSystemPrompt(): String =
        persona.systemPrompt(ownerStore.load(), memoryStore.load())

    /**
     * 设定变更后重设人格：native 层 processSystemPrompt 会 reset 上下文再注入，
     * 所以改完人设/主人/长期记忆能立即生效（本次会话历史会清空，属预期）。
     */
    private fun reapplySystemPrompt() {
        if (modelReady && ::engine.isInitialized) {
            lifecycleScope.launch(Dispatchers.IO) {
                engine.setSystemPrompt(currentSystemPrompt())
            }
        }
    }

    /** 切换宠物：封存旧记忆与聊天记录，换上新人格与它自己的记录 */
    private fun switchPet(petId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            // 先等生成真正收尾再切换 persona：生成结束回调里会用「当前」persona/messages
            // 落盘，若先换了宠物，旧对话会被写进新宠物存档。
            generationJob?.cancelAndJoin()

            withContext(Dispatchers.Main) {
                saveChat()                          // 先封存上一只的聊天记录
                personaStore.save(persona)          // 先封存上一只的记忆
                personaStore.selectPet(petId)
                persona = personaStore.load(petId)  // 载入新宠物的独立存档

                messages.clear()
                lastReply.clear()
                refreshStatus()

                // 恢复新宠物自己的聊天记录；从没聊过才播开场白
                val saved = chatStore.load(petId)
                if (saved.isNotEmpty()) {
                    messages.addAll(saved)
                    adapter.notifyDataSetChanged()
                    messagesRv.scrollToPosition(messages.size - 1)
                } else {
                    addPetMessage(persona.profile.greeting)
                }
            }

            // 模型已加载时，重新注入新人格——这是切换生效的关键
            if (modelReady && ::engine.isInitialized) {
                engine.setSystemPrompt(currentSystemPrompt())
            }
        }
    }

    /**
     * 切换模型：卸载旧模型 → 清空会话 → 切换配置 → 重新下载/加载新模型。
     * 一个 APK 支持多个模型，靠的就是这里——而不是打多个包。
     */
    private fun switchModel(modelId: String) {
        isBusy = true
        modelReady = false
        fab.isEnabled = false
        userInput.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            // 先等生成 Flow 真正收尾（它的 CancellationException 分支会把引擎状态恢复成
            // ModelReady），再卸载旧模型。用非阻塞的 cancel() 会撞上 Generating 状态，
            // 导致 cleanUp() 抛异常被吞、旧模型没释放、新模型加载失败。
            generationJob?.cancelAndJoin()

            // 引擎已加载旧模型时先卸载，回到 Initialized 才能加载新模型
            if (::engine.isInitialized) {
                try {
                    engine.cleanUp()
                } catch (e: Exception) {
                    Log.w(TAG, "cleanUp on switch failed", e)
                }
            }
            val next = ModelCatalog.find(modelId)
            withContext(Dispatchers.Main) {
                saveChat()                      // 换大脑前先落盘，聊天记录属于宠物不属于模型
                modelStore.select(modelId)
                model = next
                lastReply.clear()
                refreshModelBadge()
                // 聊天记录保留，只追加一条切换提示
                addPetMessage("（换上${model.shortName}的大脑，揉了揉眼）")
                // 走统一准备流程：下载（或校验本地已有）→ 加载
                prepareModel()
            }
        }
    }

    private fun showProgress(text: String, percent: Int) {
        progressArea.visibility = View.VISIBLE
        progressTv.text = text
        progressBar.isIndeterminate = false
        progressBar.progress = percent
    }

    /** 无确定进度的等待态（模型加载）：转圈动画 + 提示文案 */
    private fun showIndeterminateProgress(text: String) {
        progressArea.visibility = View.VISIBLE
        progressTv.text = text
        progressBar.isIndeterminate = true
    }

    private fun sendMessage() {
        val text = userInput.text.toString().trim()
        if (text.isEmpty()) {
            Toast.makeText(this, "说点什么吧", Toast.LENGTH_SHORT).show()
            return
        }
        userInput.text.clear()
        hideKeyboard()

        messages.add(Message(UUID.randomUUID().toString(), text, true))
        lastReply.clear()
        messages.add(Message(UUID.randomUUID().toString(), "", false))
        adapter.notifyDataSetChanged()
        saveChat()   // 用户消息先落盘，防止生成中被系统杀掉丢失
        // 生成期间不禁用输入框——用户可以继续打字，发送键变成「停止」可随时打断
        fab.setImageResource(R.drawable.ic_stop)

        // 把人格记忆作为上下文前缀拼进每条消息
        val enriched = persona.contextPrefix() + text

        generationJob = lifecycleScope.launch(Dispatchers.Default) {
            engine.sendUserPrompt(enriched, MAX_TOKENS)
                .onCompletion {
                    withContext(Dispatchers.Main) {
                        persona.updateAfterChat(text, lastReply.toString())
                        personaStore.save(persona)
                        saveChat()   // 回复生成完整后落盘（含被打断时的部分内容）
                        refreshStatus()
                        userInput.isEnabled = true
                        fab.isEnabled = true
                        fab.setImageResource(R.drawable.ic_send)
                    }
                }
                .catch { e ->
                    Log.e(TAG, "generation failed", e)
                    withContext(Dispatchers.Main) {
                        lastReply.append("\n[出错了：${e.message}]")
                        updateLastMessage()
                    }
                }
                .collect { token ->
                    withContext(Dispatchers.Main) {
                        lastReply.append(token)
                        updateLastMessage()
                    }
                }
        }
    }

    private fun updateLastMessage() {
        if (messages.isEmpty()) return
        val idx = messages.size - 1
        messages[idx] = messages[idx].copy(content = lastReply.toString())
        adapter.notifyItemChanged(idx)
        messagesRv.scrollToPosition(messages.size - 1)
    }

    private fun addPetMessage(text: String) {
        messages.add(Message(UUID.randomUUID().toString(), text, false))
        adapter.notifyItemInserted(messages.size - 1)
        messagesRv.scrollToPosition(messages.size - 1)
    }

    private fun refreshStatus() {
        petStatusTv.text = "${persona.mood} · 亲密度 ${persona.affinity}"
        findViewById<TextView>(R.id.pet_name).text = persona.name
        userInput.hint = "跟${persona.name}说点什么…"
        petAvatarIv.setImageResource(persona.profile.avatarRes)
        // 聊天气泡里的头像也跟着当前宠物走，否则切换后仍是上一只的脸
        adapter.setAvatar(persona.profile.avatarRes)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(userInput.windowToken, 0)
    }

    /** 定时唤醒：让宠物偶尔主动找你（只发通知，不后台推理） */
    private fun scheduleGentleWakeup() {
        val intent = Intent(this, PetAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + 6 * 60 * 60 * 1000L,
            6 * 60 * 60 * 1000L,
            pi
        )
    }

    /** 把当前宠物的聊天记录落盘（保留最近 100 条） */
    private fun saveChat() {
        if (::chatStore.isInitialized) chatStore.save(persona.petId, messages)
    }

    override fun onPause() {
        saveChat()
        super.onPause()
    }

    override fun onDestroy() {
        saveChat()
        generationJob?.cancel()
        // 引擎是进程级单例，不随 Activity 销毁：否则旋转屏幕/重建后单例的
        // llamaScope 已被 cancel，重新拿到的还是这个废实例，模型再也加载不了。
        // 原生资源随进程存活，由系统在进程结束时回收。
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PocketPet"
        private const val MAX_TOKENS = 160
    }
}
