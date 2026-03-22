package com.example.kite

// This lets our adapter hold both Headers and actual Notifications
sealed class NotificationListItem {
    data class Header(val title: String, val showMarkAll: Boolean = false) : NotificationListItem()
    data class Item(val notification: AppNotification) : NotificationListItem()
}

data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val courseId: String? = null,
    val timestamp: Long,
    var isRead: Boolean = false
)