package fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.kite.R
import com.example.kite.UserManagementAdapter
import com.google.firebase.firestore.FirebaseFirestore
import models.ProgressItem
import models.UserModel

class AdminEditFragment : Fragment() {

    private lateinit var rvAdminUsers: RecyclerView
    private lateinit var adapter: UserManagementAdapter
    private val userList = mutableListOf<UserModel>()
    private val db = FirebaseFirestore.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_admin_edit, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rvAdminUsers = view.findViewById(R.id.rvAdminUsers)
        rvAdminUsers.layoutManager = LinearLayoutManager(requireContext())

        adapter = UserManagementAdapter(userList) { selectedUser ->
            // Just show the sheet here. The UI logic belongs INSIDE the BottomSheet class!
            val bottomSheet = UserDetailsBottomSheet(selectedUser)
            bottomSheet.show(childFragmentManager, "UserDetails")
        }
        rvAdminUsers.adapter = adapter

        fetchUsers()
    }

    private fun fetchUsers() {
        db.collection("users")
            .whereEqualTo("role", "user")
            .get()
            .addOnSuccessListener { documents ->
                userList.clear()

                for (doc in documents) {
                    val id = doc.id
                    val displayName = doc.get("displayName")?.toString() ?: "Unknown"
                    val email = doc.get("email")?.toString() ?: "No email"
                    val educationLevel = doc.get("educationLevel")?.toString() ?: "N/A"
                    val topCareer = doc.get("topCareer")?.toString() ?: "None"
                    val assessmentDate = doc.get("assessmentDate")?.toString() ?: ""

                    // Grab the image URL!
                    val photoUrl = doc.get("photoUrl")?.toString() ?: ""

                    // 🔥 NEW: Parse Assessment Results safely!
                    val rawAssessmentMap = doc.get("assessmentResults") as? Map<String, Any> ?: emptyMap()
                    val parsedAssessmentResults = rawAssessmentMap.mapValues {
                        (it.value as? Number)?.toLong() ?: 0L
                    }

                    // 1. Parse Course Progress (Big Pictures)
                    val courseList = mutableListOf<ProgressItem>()
                    val courseMap = doc.get("progress.big_pictures") as? Map<String, Any>
                    courseMap?.forEach { (courseName, data) ->
                        val courseData = data as? Map<String, Any>
                        val completedLessonsArray = courseData?.get("completedLessons") as? List<String>
                        val isFinished = courseData?.get("isFinished") as? Boolean ?: false
                        courseList.add(ProgressItem(courseName, completedLessonsArray?.size ?: 0, isFinished))
                    }

                    // 2. Parse Career Progress
                    val careerList = mutableListOf<ProgressItem>()
                    val careerMap = doc.get("progress.careers") as? Map<String, Any>
                    careerMap?.forEach { (careerName, data) ->
                        val careerData = data as? Map<String, Any>
                        val completedLessonsArray = careerData?.get("completedLessons") as? List<String>
                        val isFinished = careerData?.get("isFinished") as? Boolean ?: false
                        careerList.add(ProgressItem(careerName, completedLessonsArray?.size ?: 0, isFinished))
                    }

                    userList.add(
                        UserModel(
                            id = id,
                            displayName = displayName,
                            email = email,
                            educationLevel = educationLevel,
                            topCareer = topCareer,
                            assessmentDate = assessmentDate,
                            photoUrl = photoUrl,
                            courseProgressData = courseList,
                            careerProgressData = careerList,
                            assessmentResults = parsedAssessmentResults // 🔥 Pass the scores here!
                        )
                    )
                }
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Error fetching users", Toast.LENGTH_SHORT).show()
            }
    }
}