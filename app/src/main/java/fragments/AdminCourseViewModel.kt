package fragments

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cloudinary.Cloudinary
import com.cloudinary.utils.ObjectUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AdminLessonInput(
    val title: String,
    val content: String,
    val examples: List<String>,
    val order: Int
)

class AdminCourseViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val cloudinary = Cloudinary(mapOf(
        "cloud_name" to "di2nngy2w",
        "api_key" to "YOUR_API_KEY", // Keep your keys here!
        "api_secret" to "YOUR_API_SECRET"
    ))

    private val _uploadState = MutableLiveData<Int>(0) // 0=Idle, 1=Loading, 2=Success, 3=Error, 4=Deleted
    val uploadState: LiveData<Int> = _uploadState

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    // 🔥 Added to hold fetched course data for the dropdown
    private val _fetchedCourses = MutableLiveData<List<Map<String, Any>>>()
    val fetchedCourses: LiveData<List<Map<String, Any>>> = _fetchedCourses

    private val _fetchedLessons = MutableLiveData<List<AdminLessonInput>>()
    val fetchedLessons: LiveData<List<AdminLessonInput>> = _fetchedLessons

    fun getCoursesByCategory(category: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val snapshot = db.collection("career_categories")
                    .document(category.lowercase())
                    .collection("careers")
                    .get().await()

                // 🔥 FIX: Grab the actual document ID from Firestore and force it into our map!
                val courses = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data?.toMutableMap()
                    data?.put("id", doc.id) // This guarantees we never have a blank ID!
                    data
                }
                withContext(Dispatchers.Main) { _fetchedCourses.value = courses }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { _errorMessage.value = "Failed to fetch courses: ${e.message}" }
            }
        }
    }

    fun getLessonsForCourse(category: String, courseId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 🔥 If courseId is somehow empty, stop it from crashing Firestore
                if (courseId.isEmpty()) throw Exception("Course ID is empty!")

                val snapshot = db.collection("career_categories")
                    .document(category.lowercase())
                    .collection("careers")
                    .document(courseId)
                    .collection("lessons")
                    .get().await() // Removed .orderBy from here to prevent index crashes

                val lessons = snapshot.documents.map { doc ->
                    AdminLessonInput(
                        title = doc.getString("title") ?: "",
                        content = doc.getString("content") ?: "",
                        examples = (doc.get("examples") as? List<String>) ?: emptyList(),
                        order = doc.getLong("order")?.toInt() ?: 1 // Default to 1 if missing
                    )
                }.sortedBy { it.order } // 🔥 Sort them here in Kotlin instead!

                withContext(Dispatchers.Main) { _fetchedLessons.value = lessons }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    // 🔥 Now it will show you the exact error message!
                    _errorMessage.value = "Failed to fetch lessons: ${e.message}"
                }
            }
        }
    }

    fun saveOrUpdateCoursePipeline(
        context: Context,
        imageUri: Uri?,
        existingImageUrl: String?,
        category: String,
        courseId: String,
        title: String,
        description: String,
        duration: String,
        type: String,
        isActive: Boolean,
        lessons: List<AdminLessonInput>,
        isUpdate: Boolean
    ) {
        _uploadState.value = 1

        viewModelScope.launch(Dispatchers.IO) {
            try {
                var finalImageUrl = existingImageUrl ?: ""

                // Upload new image only if a new one was selected
                if (imageUri != null) {
                    val inputStream = context.contentResolver.openInputStream(imageUri)
                    val uploadResult = cloudinary.uploader().unsignedUpload(
                        inputStream, "kite_avatars", ObjectUtils.emptyMap()
                    )
                    finalImageUrl = uploadResult["secure_url"] as String
                }

                val courseData = mapOf(
                    "id" to courseId,
                    "title" to title,
                    "description" to description,
                    "duration" to duration,
                    "imageUrl" to finalImageUrl,
                    "type" to type,
                    "enrollmentCount" to 0,
                    "totalLessons" to lessons.size,
                    "isActive" to isActive
                )

                val courseRef = db.collection("career_categories")
                    .document(category.lowercase())
                    .collection("careers")
                    .document(courseId)

                courseRef.set(courseData).await()

                val lessonsRef = courseRef.collection("lessons")

                if (isUpdate) {
                    val oldLessons = lessonsRef.get().await()
                    for (doc in oldLessons.documents) {
                        doc.reference.delete().await()
                    }
                }

                // Save new lessons
                for (lesson in lessons) {
                    val formattedDocId = "lesson_${lesson.order}" // Changes "lesson1" to "lesson_1"

                    val lessonData = mapOf(
                        "id" to formattedDocId,
                        "title" to lesson.title,
                        "content" to lesson.content,
                        "examples" to lesson.examples,
                        "order" to lesson.order
                    )
                    lessonsRef.document(formattedDocId).set(lessonData).await()
                }

                withContext(Dispatchers.Main) { _uploadState.value = 2 }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _errorMessage.value = e.message ?: "Unknown error"
                    _uploadState.value = 3
                }
            }
        }
    }

    fun deleteCourse(category: String, courseId: String) {
        _uploadState.value = 1
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val courseRef = db.collection("career_categories")
                    .document(category.lowercase())
                    .collection("careers")
                    .document(courseId)

                val lessons = courseRef.collection("lessons").get().await()
                for (doc in lessons) {
                    doc.reference.delete().await()
                }

                // Delete the main course document
                courseRef.delete().await()

                withContext(Dispatchers.Main) { _uploadState.value = 4 } // 4 = Deleted successfully
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _errorMessage.value = "Failed to delete: ${e.message}"
                    _uploadState.value = 3
                }
            }
        }
    }

    fun resetState() { _uploadState.value = 0 }
}