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
import com.example.kite.AppNotification
import com.example.kite.NotificationListItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var userListener: ListenerRegistration? = null

    private val cloudinary = Cloudinary(mapOf(
        "cloud_name" to "di2nngy2w",
        "api_key" to "YOUR_API_KEY", // Replace these!
        "api_secret" to "YOUR_API_SECRET"
    ))

    private val _isProfileUpdating = MutableLiveData<Boolean>()
    val isProfileUpdating: LiveData<Boolean> = _isProfileUpdating

    // 🔥 NEW: LiveData to hold the beautifully formatted Active Career Title
    private val _topCareerTitle = MutableLiveData<String>()
    val topCareerTitle: LiveData<String> get() = _topCareerTitle

    fun uploadProfilePicture(imageUri: Uri, context: Context) {
        _isProfileUpdating.postValue(true)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(imageUri)
                val uploadResult = cloudinary.uploader().unsignedUpload(
                    inputStream, "kite_avatars", ObjectUtils.emptyMap()
                )
                val secureUrl = uploadResult["secure_url"] as String

                val userId = auth.currentUser?.uid ?: return@launch
                db.collection("users").document(userId)
                    .update("photoUrl", secureUrl)
                    .addOnSuccessListener {
                        Toast.makeText(context, "Profile picture updated!", Toast.LENGTH_SHORT).show()
                        _isProfileUpdating.postValue(false)
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Failed to save to Firestore.", Toast.LENGTH_SHORT).show()
                        _isProfileUpdating.postValue(false)
                    }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Upload failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    _isProfileUpdating.postValue(false)
                }
            }
        }
    }

    fun updateUserProfile(firstName: String, lastName: String, educationLevel: String, context: Context) {
        val uid = auth.currentUser?.uid ?: return

        _isProfileUpdating.postValue(true)

        val newDisplayName = if (lastName.isNotEmpty()) "$firstName $lastName" else firstName
        val updates = mapOf(
            "displayName" to newDisplayName,
            "educationLevel" to educationLevel
        )

        db.collection("users").document(uid).update(updates)
            .addOnSuccessListener {
                Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                _isProfileUpdating.postValue(false)
            }
            .addOnFailureListener {
                Toast.makeText(context, "Failed to update profile.", Toast.LENGTH_SHORT).show()
                _isProfileUpdating.postValue(false)
            }
    }

    // =====================
    // COURSE PROGRESS SAVING
    // =============================
    fun saveBulkProgressUpdates(updates: Map<String, Any>) {
        val userId = auth.currentUser?.uid ?: return
        val userRef = db.collection("users").document(userId)

        userRef.update(updates).addOnFailureListener {
            userRef.set(mapOf("progress" to emptyMap<String, Any>()), SetOptions.merge())
                .addOnSuccessListener { userRef.update(updates) }
        }
    }

    fun batchSaveCourseProgress(
        category: String,
        career: String,
        basicLessons: List<String>,
        basicHighestIndex: Int,
        isBasicFinished: Boolean,
        proLessons: List<String>,
        proHighestIndex: Int,
        isProFinished: Boolean,
        certData: Map<String, String>?
    ) {
        if (basicLessons.isEmpty() && proLessons.isEmpty() && certData == null) return

        val userId = auth.currentUser?.uid ?: return

        viewModelScope.launch(Dispatchers.IO) {
            val dateFormat = java.text.SimpleDateFormat("MMMM dd, yyyy 'at' hh:mm:ss a zzzz", java.util.Locale.getDefault())
            val formattedDate = dateFormat.format(java.util.Date())

            val updates = mutableMapOf<String, Any>()

            if (basicLessons.isNotEmpty()) {
                val basePath = "progress.big_pictures.$category"
                updates["$basePath.completedLessons"] = FieldValue.arrayUnion(*basicLessons.toTypedArray())
                updates["$basePath.lastAccessedIndex"] = basicHighestIndex
                updates["$basePath.lastUpdated"] = formattedDate
                updates["$basePath.isFinished"] = isBasicFinished
            }

            if (proLessons.isNotEmpty()) {
                val basePath = "progress.careers.$career"
                updates["$basePath.completedLessons"] = FieldValue.arrayUnion(*proLessons.toTypedArray())
                updates["$basePath.lastAccessedIndex"] = proHighestIndex
                updates["$basePath.lastUpdated"] = formattedDate
                updates["$basePath.isFinished"] = isProFinished
            }

            certData?.let { cert ->
                updates["earnedCertificates"] = FieldValue.arrayUnion(cert)
            }

            val userRef = db.collection("users").document(userId)

            userRef.update(updates).addOnFailureListener {
                userRef.set(mapOf("progress" to emptyMap<String, Any>()), SetOptions.merge())
                    .addOnSuccessListener { userRef.update(updates) }
            }
        }
    }

    fun getCertificateDetails(
        courseTitle: String,
        category: String,
        lessonType: String,
        studentName: String? = null
    ): Map<String, String> {
        val dateFormat = java.text.SimpleDateFormat("MMMM dd, yyyy", java.util.Locale.getDefault())
        val formattedDate = dateFormat.format(java.util.Date())

        val certTitle = if (lessonType == "basic") {
            val readableCategory = category.replace("_", " ").replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
            "Technology Foundation - $readableCategory"
        } else {
            courseTitle
        }

        val certMap = mutableMapOf(
            "courseName" to certTitle,
            "dateEarned" to formattedDate,
            "type" to lessonType
        )

        if (studentName != null) {
            certMap["issuedToName"] = studentName
        }

        return certMap
    }

    // =====================
    // CERTIFICATE LOCK-IN
    // =============================
    fun lockInAndGetCertificate(
        courseId: String,
        courseTitle: String,
        currentProfileName: String,
        category: String,
        lessonType: String,
        onComplete: (String, String) -> Unit
    ) {
        val userId = auth.currentUser?.uid ?: return
        val userRef = db.collection("users").document(userId)

        userRef.get().addOnSuccessListener { document ->
            val realName = document.getString("displayName") ?: currentProfileName

            val certificates = document.get("certificates") as? Map<String, Map<String, String>>
            val existingCert = certificates?.get(courseId)

            if (existingCert != null) {
                val lockedName = existingCert["issuedToName"] ?: realName
                val lockedDate = existingCert["dateEarned"] ?: "Unknown Date"
                onComplete(lockedName, lockedDate)
            } else {
                val certDetails = getCertificateDetails(courseTitle, category, lessonType, realName)
                val formattedDate = certDetails["dateEarned"] ?: "Today"
                val finalCourseName = certDetails["courseName"] ?: courseTitle

                val newCertData = mapOf(
                    "issuedToName" to realName,
                    "dateEarned" to formattedDate,
                    "courseTitle" to finalCourseName,
                    "type" to lessonType
                )

                val updatePath = "certificates.$courseId"
                userRef.update(updatePath, newCertData).addOnFailureListener {
                    userRef.set(mapOf("certificates" to mapOf(courseId to newCertData)), SetOptions.merge())
                }

                onComplete(realName, formattedDate)
            }
        }.addOnFailureListener {
            val certDetails = getCertificateDetails(courseTitle, category, lessonType, currentProfileName)
            val formattedDate = certDetails["dateEarned"] ?: "Today"
            onComplete(currentProfileName, formattedDate)
        }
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

                val data = doc.data ?: emptyMap()
                _userData.postValue(data)

                // 🚀 MAGIC: Calculate the career title instantly in the background!
                calculateAndFetchTopCareer(data)
            }
    }

    // 🔥 NEW: Background calculation for Top Career
    private fun calculateAndFetchTopCareer(userData: Map<String, Any>?) {
        if (userData == null) {
            _topCareerTitle.postValue("Not specified")
            return
        }

        var bestCourseId = userData["topCareer"] as? String ?: ""

        if (bestCourseId.isEmpty()) {
            val progressMap = userData["progress"] as? Map<String, Any>
            val activeCareers = progressMap?.get("careers") as? Map<String, Map<String, Any>>
            val activeBasics = progressMap?.get("big_pictures") as? Map<String, Map<String, Any>>

            if (!activeCareers.isNullOrEmpty()) {
                bestCourseId = activeCareers.keys.first()
            } else if (!activeBasics.isNullOrEmpty()) {
                bestCourseId = activeBasics.keys.first()
            }
        }

        if (bestCourseId.isNotEmpty()) {
            db.collection("career_categories").document(bestCourseId).get()
                .addOnSuccessListener { doc ->
                    val title = doc.getString("title")
                    if (!title.isNullOrEmpty()) {
                        _topCareerTitle.postValue(title!!)
                    } else {
                        val fallback = bestCourseId.replace("_", " ").split(" ")
                            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
                        _topCareerTitle.postValue(fallback)
                    }
                }
                .addOnFailureListener {
                    val fallback = bestCourseId.replace("_", " ").split(" ")
                        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
                    _topCareerTitle.postValue(fallback)
                }
        } else {
            _topCareerTitle.postValue("Not specified")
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

            docRef.get().addOnSuccessListener { categoryDoc ->
                if (categoryDoc.exists() && categoryDoc.data != null) {
                    categoryCache[category.lowercase()] = categoryDoc.data!!
                }

                docRef.collection("careers").get()
                    .addOnSuccessListener { snapshot ->
                        snapshot.documents.forEach { doc ->
                            doc.toObject(Career::class.java)?.let { career ->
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

    private val _notifications = MutableLiveData<List<NotificationListItem>>()
    val notifications: LiveData<List<NotificationListItem>> = _notifications

    private val _isLoadingNotifications = MutableLiveData<Boolean>()
    val isLoadingNotifications: LiveData<Boolean> = _isLoadingNotifications

    private val rawNotifications = mutableListOf<AppNotification>()

    fun loadNotifications() {
        val userId = auth.currentUser?.uid ?: return

        _isLoadingNotifications.postValue(true)

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                rawNotifications.clear()

                if (document.exists()) {
                    val hasTakenAssessment = document.getBoolean("hasTakenAssessment") ?: false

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

                    val progressMap = document.get("progress") as? Map<String, Any>
                    if (progressMap != null) {
                        val basicMap = progressMap["big_pictures"] as? Map<String, Any>
                        basicMap?.forEach { (courseName, data) ->
                            analyzeCourseDataForNotifs(courseName, data as? Map<String, Any>)
                        }

                        val careerMap = progressMap["careers"] as? Map<String, Any>
                        careerMap?.forEach { (courseName, data) ->
                            analyzeCourseDataForNotifs(courseName, data as? Map<String, Any>)
                        }
                    }
                }

                buildAndPostNotificationList()
            }
            .addOnFailureListener {
                _isLoadingNotifications.postValue(false)
            }
    }

    private fun analyzeCourseDataForNotifs(courseId: String, courseData: Map<String, Any>?) {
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

    private fun buildAndPostNotificationList() {
        rawNotifications.sortByDescending { it.timestamp }

        val displayList = mutableListOf<NotificationListItem>()
        var todayAdded = false
        var olderAdded = false

        for (notif in rawNotifications) {
            if (android.text.format.DateUtils.isToday(notif.timestamp)) {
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

        _notifications.postValue(displayList)
        _isLoadingNotifications.postValue(false)
    }

    fun markAllNotificationsAsRead() {
        rawNotifications.forEach { it.isRead = true }
        buildAndPostNotificationList()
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