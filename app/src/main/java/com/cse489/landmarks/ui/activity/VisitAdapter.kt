package com.cse489.landmarks.ui.activity

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.cse489.landmarks.data.local.VisitEntity
import com.cse489.landmarks.databinding.ItemVisitBinding
import com.cse489.landmarks.util.Formatters

/** One row per visit: landmark name, visit time, distance or current status. */
class VisitAdapter : ListAdapter<VisitEntity, VisitAdapter.Holder>(Diff) {

    class Holder(val binding: ItemVisitBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemVisitBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val visit = getItem(position)
        with(holder.binding) {
            title.text = visit.landmarkTitle
            time.text = Formatters.dateTime(visit.createdAt)
            when (visit.status) {
                VisitEntity.STATUS_DONE -> {
                    status.text = "Distance: ${Formatters.distance(visit.distance)}"
                    status.setTextColor(0xFF2E7D32.toInt())
                }
                VisitEntity.STATUS_PENDING -> {
                    status.text = "Pending… (job #${visit.jobId})"
                    status.setTextColor(0xFFEF6C00.toInt())
                }
                VisitEntity.STATUS_FAILED -> {
                    status.text = "Failed: ${visit.errorMessage ?: "unknown error"}"
                    status.setTextColor(0xFFC62828.toInt())
                }
                else -> {
                    status.text = "Queued (waiting for internet)"
                    status.setTextColor(Color.GRAY)
                }
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<VisitEntity>() {
        override fun areItemsTheSame(a: VisitEntity, b: VisitEntity) = a.localId == b.localId
        override fun areContentsTheSame(a: VisitEntity, b: VisitEntity) = a == b
    }
}
