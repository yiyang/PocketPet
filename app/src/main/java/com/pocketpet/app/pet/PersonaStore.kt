package com.pocketpet.app.pet

import android.content.Context

/**
 * 人格状态的本地持久化 —— 每只宠物一份独立存档，互不污染。
 * 选中哪只宠物另存一个轻量标记，下次打开回到上次那只。
 * 全部存在 app 私有目录，不联网、不外传。
 */
class PersonaStore(private val context: Context) {

    private val selectedKey = "selected_pet"

    private fun personaFile(petId: String) =
        java.io.File(context.filesDir, "persona_$petId.json")

    private val selectedPrefs =
        context.getSharedPreferences("pocketpet", Context.MODE_PRIVATE)

    /** 当前选中的宠物 id */
    fun selectedPetId(): String =
        selectedPrefs.getString(selectedKey, PetCatalog.DEFAULT_ID) ?: PetCatalog.DEFAULT_ID

    fun selectPet(petId: String) {
        selectedPrefs.edit().putString(selectedKey, petId).apply()
    }

    /** 加载指定宠物的人格；没有存档则用出厂设定新建 */
    fun load(petId: String = selectedPetId()): Persona {
        val file = personaFile(petId)
        return if (file.exists()) {
            Persona.fromJson(file.readText()).copy(petId = petId)
        } else {
            PetCatalog.find(petId).newPersona()
        }
    }

    fun save(persona: Persona) {
        personaFile(persona.petId).writeText(persona.toJson())
    }
}
