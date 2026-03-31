package fragments

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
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
    private lateinit var etSearchUser: EditText // 🔥 NEW: Search input

    private val userList = mutableListOf<UserModel>() // Master list from database
    private val filteredList = mutableListOf<UserModel>() // Display list for the adapter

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
        etSearchUser = view.findViewById(R.id.etSearchUser) // 🔥 NEW: Bind search bar

        rvAdminUsers.layoutManager = LinearLayoutManager(requireContext())

        // 🔥 CRITICAL: Pass filteredList to the adapter, NOT userList!
        adapter = UserManagementAdapter(filteredList) { selectedUser ->
            val bottomSheet = UserDetailsBottomSheet(selectedUser)
            bottomSheet.show(childFragmentManager, "UserDetails")
        }
        rvAdminUsers.adapter = adapter

        // 🔥 NEW: Listen for typing in the search bar
        etSearchUser.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                filterUsers(s.toString())
            }
        })

        fetchUsers()
    }

    // 🔥 NEW: The actual search logic
    private fun filterUsers(query: String) {
        filteredList.clear()
        if (query.isEmpty()) {
            filteredList.addAll(userList)
        } else {
            val lowerCaseQuery = query.lowercase()
            for (user in userList) {
                // Search by Name OR by Account ID!
                if (user.displayName.lowercase().contains(lowerCaseQuery) ||
                    user.id.lowercase().contains(lowerCaseQuery)
                ) {
                    filteredList.add(user)
                }
            }
        }
        adapter.notifyDataSetChanged()
    }

    private fun fetchUsers() {
        db.collection("users")
            .whereEqualTo("role", "user")
            .get()
            .addOnSuccessListener { documents ->
                userList.clear()
                filteredList.clear() // Clear display list too

                for (doc in documents) {
                    val id = doc.id
                    val displayName = doc.get("displayName")?.toString() ?: "Unknown"
                    val email = doc.get("email")?.toString() ?: "No email"
                    val educationLevel = doc.get("educationLevel")?.toString() ?: "N/A"
                    val topCareer = doc.get("topCareer")?.toString() ?: "None"
                    val assessmentDate = doc.get("assessmentDate")?.toString() ?: ""
                    val photoUrl = doc.get("photoUrl")?.toString() ?: ""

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

                    val userModel = UserModel(
                        id = id,
                        displayName = displayName,
                        email = email,
                        educationLevel = educationLevel,
                        topCareer = topCareer,
                        assessmentDate = assessmentDate,
                        photoUrl = photoUrl,
                        courseProgressData = courseList,
                        careerProgressData = careerList,
                        assessmentResults = parsedAssessmentResults
                    )

                    userList.add(userModel)
                    filteredList.add(userModel) // Add to display list initially
                }
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Error fetching users", Toast.LENGTH_SHORT).show()
            }
    }
}