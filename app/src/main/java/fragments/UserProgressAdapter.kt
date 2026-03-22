package fragments

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.kite.R
import models.ProgressItem

class UserProgressAdapter(
    private val progressList: List<ProgressItem>
) : RecyclerView.Adapter<UserProgressAdapter.ProgressViewHolder>() {

    inner class ProgressViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvCourseName: TextView = view.findViewById(R.id.tvProgressCourseName)
        val tvCount: TextView = view.findViewById(R.id.tvProgressCount)
        val progressBar: ProgressBar = view.findViewById(R.id.pbCourseProgress)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProgressViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_user_progress, parent, false)
        return ProgressViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProgressViewHolder, position: Int) {
        val item = progressList[position]

        // 1. Format string cleanly (e.g., "mobile_developer" -> "Mobile Developer")
        val formattedName = item.courseName
            .split("_")
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

        holder.tvCourseName.text = formattedName

        // We set max to 10 as a default visual placeholder
        val defaultMaxLessons = 10
        holder.progressBar.max = defaultMaxLessons

        // 2. Handle Logic and Colors
        if (item.isFinished) {
            holder.tvCount.text = "Finished! (${item.completedCount})"
            holder.tvCount.setTextColor(Color.parseColor("#0F766E")) // Darker Teal for emphasis

            // If they are finished, visually fill the bar to the max regardless of the count
            holder.progressBar.progress = defaultMaxLessons
        } else {
            holder.tvCount.text = "${item.completedCount} Lessons"
            holder.tvCount.setTextColor(Color.parseColor("#64748B")) // Standard Slate Gray

            holder.progressBar.progress = item.completedCount
        }
    }

    override fun getItemCount() = progressList.size
}