package com.pocketpet.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.pocketpet.app.model.ModelProfile

/** 模型选择列表。当前使用的那张高亮。 */
class ModelPickerAdapter(
    private val models: List<ModelProfile>,
    private val selectedId: String,
    private val onPick: (ModelProfile) -> Unit,
) : RecyclerView.Adapter<ModelPickerAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val card: LinearLayout = view.findViewById(R.id.model_card)
        val short: TextView = view.findViewById(R.id.model_short)
        val name: TextView = view.findViewById(R.id.model_name)
        val size: TextView = view.findViewById(R.id.model_size)
        val desc: TextView = view.findViewById(R.id.model_desc)
        val selected: TextView = view.findViewById(R.id.model_selected)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_model_card, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val model = models[position]
        val isSelected = model.id == selectedId
        holder.short.text = model.shortName
        holder.name.text = model.name
        holder.size.text = model.sizeText
        holder.desc.text = model.desc
        holder.selected.visibility = if (isSelected) View.VISIBLE else View.GONE
        holder.card.setBackgroundResource(
            if (isSelected) R.drawable.bg_pet_card_selected else R.drawable.bg_pet_card
        )
        holder.card.setOnClickListener { onPick(model) }
    }

    override fun getItemCount(): Int = models.size
}
