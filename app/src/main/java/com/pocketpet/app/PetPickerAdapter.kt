package com.pocketpet.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.pocketpet.app.pet.PetProfile

/**
 * 选择页的宠物卡片网格。当前选中的那张高亮。
 */
class PetPickerAdapter(
    private val pets: List<PetProfile>,
    private val selectedId: String,
    private val onPick: (PetProfile) -> Unit,
) : RecyclerView.Adapter<PetPickerAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val card: LinearLayout = view.findViewById(R.id.pet_card)
        val avatar: ImageView = view.findViewById(R.id.pet_avatar)
        val name: TextView = view.findViewById(R.id.pet_name)
        val tagline: TextView = view.findViewById(R.id.pet_tagline)
        val selected: TextView = view.findViewById(R.id.pet_selected)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_pet_card, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val pet = pets[position]
        val isSelected = pet.id == selectedId

        holder.avatar.setImageResource(pet.avatarRes)
        holder.name.text = pet.name
        holder.tagline.text = pet.tagline
        holder.selected.visibility = if (isSelected) View.VISIBLE else View.GONE
        holder.card.setBackgroundResource(
            if (isSelected) R.drawable.bg_pet_card_selected else R.drawable.bg_pet_card
        )
        holder.card.setOnClickListener { onPick(pet) }
    }

    override fun getItemCount(): Int = pets.size
}
