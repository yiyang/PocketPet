package com.pocketpet.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.pocketpet.app.model.ModelCatalog
import com.pocketpet.app.model.ModelStore

/** 选择用哪个模型当宠物的大脑。选中即返回，由 MainActivity 应用切换。 */
class ModelPickerActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_model_picker)

        val currentId = intent.getStringExtra(EXTRA_CURRENT_ID)
            ?: ModelStore(this).selectedId()

        findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.model_list).apply {
            layoutManager = LinearLayoutManager(this@ModelPickerActivity)
            adapter = ModelPickerAdapter(ModelCatalog.all, currentId) { model ->
                setResult(RESULT_OK, Intent().putExtra(EXTRA_MODEL_ID, model.id))
                finish()
            }
        }
    }

    companion object {
        const val EXTRA_CURRENT_ID = "current_model_id"
        const val EXTRA_MODEL_ID = "model_id"

        fun open(context: Context, currentId: String) =
            Intent(context, ModelPickerActivity::class.java).putExtra(EXTRA_CURRENT_ID, currentId)
    }
}
