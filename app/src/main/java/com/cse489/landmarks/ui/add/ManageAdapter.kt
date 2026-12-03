package com.cse489.landmarks.ui.add

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.cse489.landmarks.R
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.databinding.ItemManageBinding
import com.cse489.landmarks.util.Formatters

/** Compact landmark row with one action button ("Delete" for active, "Restore" for deleted). */
class ManageAdapter(
    private val actionLabel: String,
    private val onAction: (LandmarkEntity) -> Unit,
) : ListAdapter<LandmarkEntity, ManageAdapter.Holder>(Diff) {

    class Holder(val binding: ItemManageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemManageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            title.text = item.title
            subtitle.text = "${Formatters.score(item.score)}  •  ${Formatters.coords(item.lat, item.lon)}"
            image.load(item.imageUrl) {
                placeholder(R.drawable.ic_image_placeholder)
                error(R.drawable.ic_image_placeholder)
            }
            actionButton.text = actionLabel
            actionButton.setOnClickListener { onAction(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<LandmarkEntity>() {
        override fun areItemsTheSame(a: LandmarkEntity, b: LandmarkEntity) = a.id == b.id
        override fun areContentsTheSame(a: LandmarkEntity, b: LandmarkEntity) = a == b
    }
}
