package com.example.kite

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView

class CurriculumAdapter(
    private val items: MutableList<CurriculumItem>,
    private val onLessonClick: (CurriculumItem.Lesson) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_LESSON = 1
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is CurriculumItem.Header -> TYPE_HEADER
            is CurriculumItem.Lesson -> TYPE_LESSON
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            val view = inflater.inflate(R.layout.item_curriculum_header, parent, false)
            HeaderViewHolder(view)
        } else {
            val view = inflater.inflate(R.layout.item_curriculum_lesson, parent, false)
            LessonViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = items[position]
        if (holder is HeaderViewHolder && item is CurriculumItem.Header) {
            holder.tvTitle.text = item.title
        } else if (holder is LessonViewHolder && item is CurriculumItem.Lesson) {
            bindLesson(holder, item)
        }
    }

    private fun bindLesson(holder: LessonViewHolder, item: CurriculumItem.Lesson) {
        holder.tvTitle.text = item.lessonData.title
        holder.tvNumber.text = item.lessonData.order.toString()

        // 🔥 Find the max order for this specific section (e.g., basic or professional)
        val maxOrderForThisSection = items
            .filterIsInstance<CurriculumItem.Lesson>()
            .filter { it.type == item.type }
            .maxOfOrNull { it.lessonData.order } ?: 0

        // 🔥 Dynamically calculate halfway and final points!
        val halfwayIndex = maxOrderForThisSection / 2
        val isLastLesson = (item.lessonData.order == maxOrderForThisSection)
        val isCheckpointLesson = (item.lessonData.order == halfwayIndex)

        // Show badge on Halfway Lesson or Last Lesson
        if (isCheckpointLesson || isLastLesson) {
            holder.tvCheckpointBadge.visibility = View.VISIBLE

            if (isLastLesson) {
                holder.tvCheckpointBadge.text = "🏆 Final Quiz Next!"
                holder.tvCheckpointBadge.setTextColor(Color.parseColor("#B45309")) // Darker Orange
                holder.tvCheckpointBadge.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#FEF3C7")) // Light Orange
            } else {
                holder.tvCheckpointBadge.text = "🧠 Checkpoint Next!"
                holder.tvCheckpointBadge.setTextColor(Color.parseColor("#0F766E")) // Teal
                holder.tvCheckpointBadge.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#E0F2F1")) // Light Teal
            }
        } else {
            holder.tvCheckpointBadge.visibility = View.GONE
        }

        when {
            item.isCompleted -> {
                holder.ivStatus.setImageResource(R.drawable.ic_check_circle)
                holder.ivStatus.setColorFilter(Color.parseColor("#14B8A6")) // Teal
                holder.flNumber.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#CCFBF1"))
                holder.tvNumber.setTextColor(Color.parseColor("#0F766E"))
                holder.itemView.alpha = 1.0f
            }
            item.isLocked -> {
                holder.ivStatus.setImageResource(R.drawable.ic_lock)
                holder.ivStatus.setColorFilter(Color.parseColor("#9CA3AF")) // Gray
                holder.flNumber.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#F3F4F6"))
                holder.tvNumber.setTextColor(Color.parseColor("#9CA3AF"))
                holder.itemView.alpha = 0.5f
            }
            else -> {
                holder.ivStatus.setImageResource(R.drawable.ic_play_circle)
                holder.ivStatus.setColorFilter(Color.parseColor("#F59E0B")) // Orange/Amber
                holder.flNumber.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#CCFBF1"))
                holder.tvNumber.setTextColor(Color.parseColor("#0F766E"))
                holder.itemView.alpha = 1.0f
            }
        }

        holder.itemView.setOnClickListener {
            if (!item.isLocked) onLessonClick(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun getItems(): MutableList<CurriculumItem> = items

    fun updateItems(newItems: List<CurriculumItem>) {
        val diffResult = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = items.size
            override fun getNewListSize() = newItems.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val oldItem = items[oldItemPosition]
                val newItem = newItems[newItemPosition]
                return if (oldItem is CurriculumItem.Header && newItem is CurriculumItem.Header) {
                    oldItem.title == newItem.title
                } else if (oldItem is CurriculumItem.Lesson && newItem is CurriculumItem.Lesson) {
                    oldItem.lessonData.id == newItem.lessonData.id
                } else false
            }

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                val oldItem = items[oldItemPosition]
                val newItem = newItems[newItemPosition]
                return oldItem == newItem
            }
        })

        items.clear()
        items.addAll(newItems)
        diffResult.dispatchUpdatesTo(this)
    }

    class HeaderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitle: TextView = view.findViewById(R.id.tvHeaderTitle)
    }

    class LessonViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val flNumber: FrameLayout = view.findViewById(R.id.flLessonNumber)
        val tvNumber: TextView = view.findViewById(R.id.tvLessonNumber)
        val tvTitle: TextView = view.findViewById(R.id.tvLessonTitle)
        val ivStatus: ImageView = view.findViewById(R.id.ivStatus)
        val tvCheckpointBadge: TextView = view.findViewById(R.id.tvCheckpointBadge)
    }
}