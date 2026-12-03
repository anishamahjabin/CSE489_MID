package com.cse489.landmarks.ui.landmarks

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.cse489.landmarks.R
import com.cse489.landmarks.data.local.LandmarkEntity
import com.cse489.landmarks.databinding.ItemLandmarkBinding
import com.cse489.landmarks.util.Formatters
import java.util.Locale

/** RecyclerView adapter for the Landmarks tab. DiffUtil keeps updates smooth when data changes. */
class LandmarkAdapter(
    private val onVisit: (LandmarkEntity) -> Unit,
) : ListAdapter<LandmarkEntity, LandmarkAdapter.Holder>(Diff) {

    class Holder(val binding: ItemLandmarkBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemLandmarkBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            title.text = item.title
            score.text = Formatters.score(item.score)
            details.text = String.format(
                Locale.US, "Visits: %s  •  Avg distance: %s",
                item.visitCount?.toString() ?: "—", Formatters.distance(item.avgDistance)
            )
            // Coil caches images on disk, so they still show offline after the first load.
            image.load(item.imageUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_image_placeholder)
                error(R.drawable.ic_image_placeholder)
            }
            visitButton.setOnClickListener { onVisit(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<LandmarkEntity>() {
        override fun areItemsTheSame(a: LandmarkEntity, b: LandmarkEntity) = a.id == b.id
        override fun areContentsTheSame(a: LandmarkEntity, b: LandmarkEntity) = a == b
    }
}
