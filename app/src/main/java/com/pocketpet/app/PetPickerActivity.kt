package com.pocketpet.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.pocketpet.app.pet.PetCatalog
import com.pocketpet.app.pet.PersonaStore

/**
 * 选择哪只宠物住进手机。选中即返回，结果交给 MainActivity 应用。
 */
class PetPickerActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pet_picker)

        val currentId = intent.getStringExtra(EXTRA_CURRENT_ID)
            ?: PersonaStore(this).selectedPetId()

        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.pet_grid).apply {
            layoutManager = GridLayoutManager(this@PetPickerActivity, 2)
            adapter = PetPickerAdapter(PetCatalog.all, currentId) { pet ->
                setResult(RESULT_OK, Intent().putExtra(EXTRA_PET_ID, pet.id))
                finish()
            }
        }
    }

    companion object {
        const val EXTRA_CURRENT_ID = "current_id"
        const val EXTRA_PET_ID = "pet_id"

        fun open(context: Context, currentId: String) =
            Intent(context, PetPickerActivity::class.java).putExtra(EXTRA_CURRENT_ID, currentId)
    }
}
