package com.example.kite

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import models.UserModel
import kotlin.math.abs

class UserManagementAdapter(
    private val userList: List<UserModel>,
    private val onUserClick: (UserModel) -> Unit
) : RecyclerView.Adapter<UserManagementAdapter.UserViewHolder>() {

    inner class UserViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val avatarContainer: FrameLayout = view.findViewById(R.id.userAvatarContainer)
        val avatarInitial: TextView = view.findViewById(R.id.userAvatarInitial)
        val ivAvatarImage: ImageView = view.findViewById(R.id.ivAvatarImage) // Added ImageView
        val tvUserName: TextView = view.findViewById(R.id.tvUserName)
        val tvUserCourse: TextView = view.findViewById(R.id.tvUserCourse)

        init {
            view.setOnClickListener {
                onUserClick(userList[adapterPosition])
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_user_management, parent, false)
        return UserViewHolder(view)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = userList[position]
        holder.tvUserName.text = user.displayName.ifEmpty { "Unknown User" }
        holder.tvUserCourse.text = "Top Career: ${user.topCareer.replaceFirstChar { it.uppercase() }}"

        // Avatar logic
        if (user.photoUrl.isNotEmpty()) {
            // Show Image, Hide Initial
            holder.avatarInitial.visibility = View.GONE
            holder.ivAvatarImage.visibility = View.VISIBLE

            Glide.with(holder.itemView.context)
                .load(user.photoUrl)
                .circleCrop() // Makes it perfectly round
                .into(holder.ivAvatarImage)

            holder.avatarContainer.backgroundTintList = null // Remove color tint if image exists
        } else {
            // Show Initial, Hide Image
            holder.avatarInitial.visibility = View.VISIBLE
            holder.ivAvatarImage.visibility = View.GONE

            val initial = user.displayName.firstOrNull()?.uppercase() ?: "U"
            holder.avatarInitial.text = initial

            val colorHex = getAvatarColorHex(user.displayName)
            holder.avatarContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorHex))
        }
    }

    override fun getItemCount() = userList.size

    private fun getAvatarColorHex(name: String): String {
        val colors = listOf("#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#00BCD4", "#009688", "#4CAF50")
        return colors[abs(name.hashCode()) % colors.size]
    }
}