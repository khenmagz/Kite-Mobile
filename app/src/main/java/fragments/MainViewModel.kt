package fragments

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class MainViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var userListener: ListenerRegistration? = null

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
            db.collection("career_categories").document(category)
                .collection("careers").get()
                .addOnSuccessListener { snapshot ->
                    snapshot.documents.forEach { doc ->
                        doc.toObject(Career::class.java)?.let { career ->
                            career.category = category.replaceFirstChar { it.uppercase() }
                            tempList.add(career)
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
        }
    }

    // =============================
    // CATEGORY CACHE (Home + Profile)
    // =============================
    private val categoryCache = mutableMapOf<String, Map<String, Any>>()

    fun getCategoryData(category: String, onResult: (Map<String, Any>?) -> Unit) {
        if (categoryCache.containsKey(category)) {
            onResult(categoryCache[category])
            return
        }

        db.collection("career_categories").document(category).get()
            .addOnSuccessListener { doc ->
                val data = doc?.data
                if (data != null) categoryCache[category] = data
                onResult(data)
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