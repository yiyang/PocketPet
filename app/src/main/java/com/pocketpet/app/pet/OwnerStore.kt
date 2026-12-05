package com.pocketpet.app.pet

import android.content.Context
import java.io.File

/** 主人人设的本地持久化 —— 全局一份，存在 app 私有目录。 */
class OwnerStore(private val context: Context) {

    private val file: File get() = File(context.filesDir, "owner.json")

    fun load(): OwnerProfile =
        if (file.exists()) OwnerProfile.fromJson(file.readText()) else OwnerProfile()

    fun save(profile: OwnerProfile) {
        file.writeText(profile.toJson())
    }
}
