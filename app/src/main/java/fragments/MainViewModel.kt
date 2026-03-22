package fragments

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cloudinary.Cloudinary
import com.cloudinary.utils.ObjectUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var userListener: ListenerRegistration? = null

    private val cloudinary = Cloudinary(mapOf(
        "cloud_name" to "di2nngy2w",
        "api_key" to "YOUR_API_KEY", // Replace these!
        "api_secret" to "YOUR_API_SECRET"
    ))

    fun uploadProfilePicture(imageUri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Safely open the stream
                val inputStream = context.contentResolver.openInputStream(imageUri)

                // Upload to Cloudinary
                val uploadResult = cloudinary.uploader().unsignedUpload(
                    inputStream,
                    "kite_avatars",
                    ObjectUtils.emptyMap()
                )

                val secureUrl = uploadResult["secure_url"] as String

                // Save to Firestore
                val userId = auth.currentUser?.uid ?: return@launch
                db.collection("users").document(userId)
                    .update("photoUrl", secureUrl)
                    .addOnSuccessListener {
                        Toast.makeText(context, "Profile picture updated!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Failed to save to Firestore.", Toast.LENGTH_SHORT).show()
                    }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Upload failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // 🔥 NEW: =====================
    // PROFILE UPDATES
    // =============================
    fun updateUserProfile(firstName: String, lastName: String, educationLevel: String, context: Context) {
        val uid = auth.currentUser?.uid ?: return

        // Re-combine the first and last name for Firebase
        val newDisplayName = if (lastName.isNotEmpty()) "$firstName $lastName" else firstName

        val updates = mapOf(
            "displayName" to newDisplayName,
            "educationLevel" to educationLevel
        )

        db.collection("users").document(uid).update(updates)
            .addOnSuccessListener {
                Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(context, "Failed to update profile.", Toast.LENGTH_SHORT).show()
            }
    }

    // 🔥 NEW: =====================
    // COURSE PROGRESS SAVING
    // =============================
    fun saveBulkProgressUpdates(updates: Map<String, Any>) {
        val userId = auth.currentUser?.uid ?: return
        val userRef = db.collection("users").document(userId)

        // Fire away to Firebase safely in the background!
        userRef.update(updates).addOnFailureListener {
            // Fallback if the map structure doesn't exist yet
            userRef.set(mapOf("progress" to emptyMap<String, Any>()), SetOptions.merge())
                .addOnSuccessListener { userRef.update(updates) }
        }
    }

    fun getCertificateDetails(
        courseTitle: String,
        category: String,
        lessonType: String
    ): Map<String, String> {
        val dateFormat = java.text.SimpleDateFormat("MMMM dd, yyyy", java.util.Locale.getDefault())
        val formattedDate = dateFormat.format(java.util.Date())

        // Format the title beautifully
        val certTitle = if (lessonType == "basic") {
            val readableCategory = category.replace("_", " ").replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
            "Technology Foundation - $readableCategory"
        } else {
            courseTitle
        }

        return mapOf(
            "courseName" to certTitle,
            "dateEarned" to formattedDate,
            "type" to lessonType
        )
    }

    // =============================
    // USER DATA (Shared to all fragments)
    // =============================
    private val _userData = MutableLiveData<Map<String, Any>>()
    val userData: LiveData<Map<String, Any>> = _userData

    fun startUserListener() {
        val uid = auth.currentUser?.uid ?: return

        if (userListener != null) return

        userListener = db.collection("users").document(uid)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener
                _userData.postValue(doc.data ?: emptyMap())
            }
    }

    private val _currentLessons = MutableLiveData<List<Any>>()
    val currentLessons: LiveData<List<Any>> = _currentLessons

    fun clearCurrentLessons() {
        _currentLessons.postValue(emptyList())
    }

    // =============================
    // COURSES
    // =============================
    private val _coursesLiveData = MutableLiveData<List<Career>>()
    val coursesLiveData: LiveData<List<Career>> = _coursesLiveData

    private var isCoursesLoaded = false

    fun loadCoursesIfNeeded() {
        if (!isCoursesLoaded) reloadCourses()
    }

    fun reloadCourses() {
        val categories = listOf("business", "communication", "engineering", "healthcare", "technology")
        val tempList = mutableListOf<Career>()
        var loadedCount = 0

        for (category in categories) {
            val docRef = db.collection("career_categories").document(category)

            // 🔥 FIX: Fetch and cache the root category details first!
            docRef.get().addOnSuccessListener { categoryDoc ->
                if (categoryDoc.exists() && categoryDoc.data != null) {
                    categoryCache[category.lowercase()] = categoryDoc.data!!
                }

                // Now fetch the careers subcollection exactly as you had it
                // Inside MainViewModel's reloadCourses() function:

                docRef.collection("careers").get()
                    .addOnSuccessListener { snapshot ->
                        snapshot.documents.forEach { doc ->
                            doc.toObject(Career::class.java)?.let { career ->

                                // 🔥 THE FIX: Safely extract the exact boolean field directly from the document
                                // This completely bypasses the Kotlin 'is' prefix mapping bug!
                                val isCourseActive = doc.getBoolean("isActive") ?: true

                                if (isCourseActive) {
                                    career.id = doc.id
                                    career.category = category.replaceFirstChar { it.uppercase() }

                                    career.enrollmentCount = doc.getLong("enrollmentCount")?.toInt() ?: 0
                                    career.totalLessons = doc.getLong("totalLessons")?.toInt() ?: 0

                                    tempList.add(career)
                                }

                            }
                        }

                        loadedCount++
                        if (loadedCount == categories.size) {
                            isCoursesLoaded = true
                            _coursesLiveData.postValue(tempList)
                        }
                    }
                    .addOnFailureListener {
                        loadedCount++
                        if (loadedCount == categories.size) {
                            isCoursesLoaded = true
                            _coursesLiveData.postValue(tempList)
                        }
                    }
            }.addOnFailureListener {
                loadedCount++
                if (loadedCount == categories.size) {
                    isCoursesLoaded = true
                    _coursesLiveData.postValue(tempList)
                }
            }
        }
    }

    private val categoryCache = mutableMapOf<String, Map<String, Any>>()

    fun getCategoryData(category: String, onResult: (Map<String, Any>?) -> Unit) {
        val lowerCategory = category.lowercase()

        if (categoryCache.containsKey(lowerCategory)) {
            onResult(categoryCache[lowerCategory])
            return
        }

        db.collection("career_categories").document(lowerCategory).get()
            .addOnSuccessListener { doc ->
                if (doc.exists() && doc.data != null) {
                    categoryCache[lowerCategory] = doc.data!!
                    onResult(doc.data)
                } else {
                    val capCategory = lowerCategory.replaceFirstChar { it.uppercase() }
                    db.collection("career_categories").document(capCategory).get()
                        .addOnSuccessListener { capDoc ->
                            if (capDoc.exists() && capDoc.data != null) {
                                categoryCache[lowerCategory] = capDoc.data!!
                                onResult(capDoc.data)
                            } else {
                                onResult(null)
                            }
                        }
                        .addOnFailureListener { onResult(null) }
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    override fun onCleared() {
        super.onCleared()
        userListener?.remove()
    }
}