package com.example.kite

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import fragments.Career

class CareerAdapter(
    private val careerList: List<Career>,
    private val onItemClick: (Career) -> Unit
) : RecyclerView.Adapter<CareerAdapter.CareerViewHolder>() {

    class CareerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvTitle: TextView = itemView.findViewById(R.id.tvLessonTitle)
        val tvDescription: TextView = itemView.findViewById(R.id.tvDescription)
        val tvDuration: TextView = itemView.findViewById(R.id.tvDuration)
        val tvCategory: TextView = itemView.findViewById(R.id.tvCategory)
        val tvDifficulty: TextView = itemView.findViewById(R.id.tvDifficulty)
        val tvReadMore: TextView = itemView.findViewById(R.id.tvReadMore)
        val ivCourseImage: ImageView = itemView.findViewById(R.id.ivCourseImage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CareerViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_lesson, parent, false)
        return CareerViewHolder(view)
    }

    override fun onBindViewHolder(holder: CareerViewHolder, position: Int) {
        val career = careerList[position]




        holder.itemView.setOnClickListener {
            onItemClick(career)
        }

        holder.tvTitle.text = career.title
        holder.tvCategory.text = career.category
        holder.tvDifficulty.text = career.type?.replace("_", " ")?.replaceFirstChar { it.uppercase() }

        // 🔥 FIX FOR LESSONS & ENROLLMENT:
        // 1. Grab the duration (e.g. "10 lessons"). If it's missing in DB, use "0 lessons".
        val lessonText = if (career.totalLessons > 0) {
            "${career.totalLessons} lessons"
        } else {
            career.duration ?: "0 lessons"
        }        // 2. Format the string to look exactly how you want
        holder.tvDuration.text = "$lessonText || Students enrolled : ${career.enrollmentCount}"
        holder.ivCourseImage.load(career.imageUrl) {
            crossfade(true)
            placeholder(android.R.color.darker_gray)
            error(android.R.color.darker_gray)
        }

        val fullDescription = career.description ?: ""
        val sentences = fullDescription.split(". ")

        if (sentences.size > 1) {
            val firstSentence = sentences[0] + "."
            holder.tvDescription.text = firstSentence
            holder.tvReadMore.visibility = View.VISIBLE
            holder.tvReadMore.text = "Read more"

            var isExpanded = false
            holder.tvReadMore.setOnClickListener {
                isExpanded = !isExpanded
                if (isExpanded) {
                    holder.tvDescription.text = fullDescription
                    holder.tvReadMore.text = "Read less"
                } else {
                    holder.tvDescription.text = firstSentence
                    holder.tvReadMore.text = "Read more"
                }
            }
        } else {
            holder.tvDescription.text = fullDescription
            holder.tvReadMore.visibility = View.GONE
        }
    }

    override fun getItemCount(): Int = careerList.size
}