package com.example.kite

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class NotificationAdapter(
    private var items: List<NotificationListItem>,
    private val onMarkAllRead: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ITEM = 1
    }

    fun updateData(newItems: List<NotificationListItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is NotificationListItem.Header -> TYPE_HEADER
            is NotificationListItem.Item -> TYPE_ITEM
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderViewHolder(inflater.inflate(R.layout.item_notification_header, parent, false))
        } else {
            ItemViewHolder(inflater.inflate(R.layout.item_notification_card, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is NotificationListItem.Header -> {
                val headerHolder = holder as HeaderViewHolder
                headerHolder.tvTitle.text = item.title

                if (item.showMarkAll) {
                    headerHolder.tvMarkAll.visibility = View.VISIBLE
                    headerHolder.tvMarkAll.setOnClickListener { onMarkAllRead() }
                } else {
                    headerHolder.tvMarkAll.visibility = View.GONE
                }
            }
            is NotificationListItem.Item -> {
                val itemHolder = holder as ItemViewHolder
                itemHolder.tvTitle.text = item.notification.title
                itemHolder.tvMessage.text = item.notification.message

                itemHolder.unreadDot.visibility = if (item.notification.isRead) View.INVISIBLE else View.VISIBLE
            }
        }
    }

    override fun getItemCount() = items.size

    class HeaderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitle: TextView = view.findViewById(R.id.tvHeaderTitle)
        val tvMarkAll: TextView = view.findViewById(R.id.tvMarkAllAsRead)
    }

    class ItemViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitle: TextView = view.findViewById(R.id.tvNotifTitle)
        val tvMessage: TextView = view.findViewById(R.id.tvNotifMessage)
        val unreadDot: View = view.findViewById(R.id.unreadDot)
    }
}