package fragments

import android.os.Bundle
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
import com.example.kite.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MailFragment : Fragment() {

    private lateinit var rvNotifications: RecyclerView
    private lateinit var tvEmptyMail: TextView

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val notificationsList = mutableListOf<AppNotification>()
    private lateinit var adapter: NotificationAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_mail, container, false)

        rvNotifications = view.findViewById(R.id.rvNotifications)
        tvEmptyMail = view.findViewById(R.id.tvEmptyMail)

        rvNotifications.layoutManager = LinearLayoutManager(requireContext())
        adapter = NotificationAdapter(notificationsList)
        rvNotifications.adapter = adapter

        fetchUnfinishedCourses()

        return view
    }

    private fun fetchUnfinishedCourses() {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                notificationsList.clear()

                if (document.exists() && document.contains("progress")) {
                    val progressMap = document.get("progress") as? Map<String, Any> ?: return@addOnSuccessListener

                    // 1. Check Basic / Big Picture Courses
                    val basicMap = progressMap["big_pictures"] as? Map<String, Any>
                    basicMap?.forEach { (courseName, data) ->
                        checkAndAddNotification(courseName, data as? Map<String, Any>)
                    }

                    // 2. Check Career / Professional Courses
                    val careerMap = progressMap["careers"] as? Map<String, Any>
                    careerMap?.forEach { (courseName, data) ->
                        checkAndAddNotification(courseName, data as? Map<String, Any>)
                    }
                }

                // Update UI based on whether they have notifications or not
                if (notificationsList.isEmpty()) {
                    tvEmptyMail.visibility = View.VISIBLE
                    rvNotifications.visibility = View.GONE
                } else {
                    tvEmptyMail.visibility = View.GONE
                    rvNotifications.visibility = View.VISIBLE
                    adapter.notifyDataSetChanged()
                }
            }
            .addOnFailureListener { e ->
                Log.e("MailFragment", "Error fetching progress for notifications", e)
            }
    }

    private fun checkAndAddNotification(courseId: String, courseData: Map<String, Any>?) {
        if (courseData == null) return

        val isFinished = courseData["isFinished"] as? Boolean ?: false
        val completedLessons = courseData["completedLessons"] as? List<*> ?: emptyList<Any>()

        // Grab the timestamp (defaults to 0 if it doesn't exist yet)
        val lastUpdated = courseData["lastUpdated"] as? Long ?: 0L

        // 🔥 THE MATH: Calculate if 24 hours have passed
        val twentyFourHoursInMillis = 24 * 60 * 60 * 1000L
        val currentTime = System.currentTimeMillis()
        val timeSinceLastActivity = currentTime - lastUpdated

        // Condition: Not finished AND has completed at least 1 lesson AND 24 hours have passed
        if (!isFinished && completedLessons.isNotEmpty() && timeSinceLastActivity >= twentyFourHoursInMillis) {

            // Format the course ID to look nice (e.g., "mobile_developer" -> "Mobile Developer")
            val prettyCourseName = courseId.replace("_", " ").split(" ")
                .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }

            notificationsList.add(
                AppNotification(
                    title = "Keep your momentum going! 🚀",
                    message = "It's been a while! You left some unfinished lessons in $prettyCourseName. Jump back in today!",
                    courseId = courseId
                )
            )
        }
    }
}