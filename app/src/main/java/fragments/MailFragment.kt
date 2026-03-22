package fragments

import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.kite.AppNotification
import com.example.kite.NotificationAdapter
import com.example.kite.NotificationListItem
import com.example.kite.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID

class MailFragment : Fragment() {

    private lateinit var rvNotifications: RecyclerView
    private lateinit var tvEmptyMail: TextView

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // We store the raw notifications here
    private val rawNotifications = mutableListOf<AppNotification>()
    private lateinit var adapter: NotificationAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_mail, container, false)

        rvNotifications = view.findViewById(R.id.rvNotifications)
        tvEmptyMail = view.findViewById(R.id.tvEmptyMail)

        rvNotifications.layoutManager = LinearLayoutManager(requireContext())

        adapter = NotificationAdapter(emptyList()) {
            markAllAsRead()
        }
        rvNotifications.adapter = adapter

        fetchNotificationsData()

        return view
    }

    private fun fetchNotificationsData() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                // 🔥 FIX: Prevent crash if fragment is destroyed before data returns
                if (!isAdded) return@addOnSuccessListener

                rawNotifications.clear()

                if (document.exists()) {
                    val hasTakenAssessment = document.getBoolean("hasTakenAssessment") ?: false

                    // 1. Core Feature: Assessment / Welcome Notification
                    if (hasTakenAssessment) {
                        rawNotifications.add(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                title = "Assessment Complete!",
                                message = "Your personalized career path is ready. Explore your recommended courses.",
                                timestamp = System.currentTimeMillis() - 10000
                            )
                        )
                    } else {
                        rawNotifications.add(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                title = "Welcome to Kite!",
                                message = "Take your first career assessment to unlock personalized course recommendations.",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }

                    // 2. Analyze Course Progress
                    val progressMap = document.get("progress") as? Map<String, Any>
                    if (progressMap != null) {
                        val basicMap = progressMap["big_pictures"] as? Map<String, Any>
                        basicMap?.forEach { (courseName, data) ->
                            analyzeCourseData(courseName, data as? Map<String, Any>)
                        }

                        val careerMap = progressMap["careers"] as? Map<String, Any>
                        careerMap?.forEach { (courseName, data) ->
                            analyzeCourseData(courseName, data as? Map<String, Any>)
                        }
                    }
                }

                buildAndDisplayList()
            }
            .addOnFailureListener { e ->
                Log.e("MailFragment", "Error fetching notifications", e)
            }
    }

    private fun analyzeCourseData(courseId: String, courseData: Map<String, Any>?) {
        if (courseData == null) return

        val isFinished = courseData["isFinished"] as? Boolean ?: false
        val completedLessons = courseData["completedLessons"] as? List<*> ?: emptyList<Any>()
        val lastUpdated = courseData["lastUpdated"] as? Long ?: 0L

        val prettyCourseName = courseId.replace("_", " ").split(" ")
            .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }

        if (isFinished) {
            rawNotifications.add(
                AppNotification(
                    id = UUID.randomUUID().toString(),
                    title = "Course Completed! 🎉",
                    message = "Amazing job finishing $prettyCourseName. Keep up the great work!",
                    timestamp = lastUpdated
                )
            )
        } else if (completedLessons.isNotEmpty()) {
            val twentyFourHoursInMillis = 24 * 60 * 60 * 1000L
            val currentTime = System.currentTimeMillis()

            if (currentTime - lastUpdated >= twentyFourHoursInMillis) {
                rawNotifications.add(
                    AppNotification(
                        id = UUID.randomUUID().toString(),
                        title = "Keep your momentum going! 🚀",
                        message = "You left some unfinished lessons in $prettyCourseName. Jump back in today!",
                        timestamp = lastUpdated + twentyFourHoursInMillis
                    )
                )
            }
        }
    }

    private fun buildAndDisplayList() {
        if (rawNotifications.isEmpty()) {
            tvEmptyMail.visibility = View.VISIBLE
            rvNotifications.visibility = View.GONE
            return
        }

        tvEmptyMail.visibility = View.GONE
        rvNotifications.visibility = View.VISIBLE

        rawNotifications.sortByDescending { it.timestamp }

        val displayList = mutableListOf<NotificationListItem>()
        var todayAdded = false
        var olderAdded = false

        for (notif in rawNotifications) {
            if (DateUtils.isToday(notif.timestamp)) {
                if (!todayAdded) {
                    displayList.add(NotificationListItem.Header("Today", showMarkAll = true))
                    todayAdded = true
                }
            } else {
                if (!olderAdded) {
                    displayList.add(NotificationListItem.Header("Earlier", showMarkAll = !todayAdded))
                    olderAdded = true
                }
            }
            displayList.add(NotificationListItem.Item(notif))
        }

        adapter.updateData(displayList)
    }

    private fun markAllAsRead() {
        rawNotifications.forEach { it.isRead = true }
        buildAndDisplayList()
    }
}