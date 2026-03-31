package fragments

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.kite.CurriculumItem
import com.example.kite.LessonData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CourseViewModel : ViewModel() {

    private val _curriculumLiveData = MutableLiveData<List<CurriculumItem>>()
    val curriculumLiveData: LiveData<List<CurriculumItem>> get() = _curriculumLiveData

    private val _progressLiveData = MutableLiveData<Int>()
    val progressLiveData: LiveData<Int> get() = _progressLiveData

    private val rawBasicLessonsCache = mutableMapOf<String, List<LessonData>>()
    private val rawProLessonsCache = mutableMapOf<String, List<LessonData>>()

    private val localBasicCompletedCache = mutableMapOf<String, MutableSet<String>>()
    private val localProCompletedCache = mutableMapOf<String, MutableSet<String>>()

    private var preloadedQuestions: QuerySnapshot? = null

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var userListener: ListenerRegistration? = null
    private var userDocumentSnapshot: DocumentSnapshot? = null

    private var currentCategory = ""
    private var currentCareer = ""

    private var basicListener: ListenerRegistration? = null
    private var proListener: ListenerRegistration? = null

    private var hasTurboPreloaded = false

    fun updateCurriculum(category: String, career: String, newList: List<CurriculumItem>) {
        _curriculumLiveData.value = newList
    }

    fun updateProgress(percent: Int) {
        _progressLiveData.value = percent
    }

    fun clearCurrentCurriculum() {
        _curriculumLiveData.value = emptyList()
        _progressLiveData.value = 0
    }

    private fun preloadAssessmentQuestions() {
        if (preloadedQuestions != null) return
        db.collection("assessment_questions").get()
            .addOnSuccessListener { snapshot -> preloadedQuestions = snapshot }
            .addOnFailureListener { Log.e("NavDebug", "❌ Failed to preload questions.") }
    }

    fun getAssessmentQuestionsInstantly(onResult: (QuerySnapshot?) -> Unit) {
        if (preloadedQuestions != null) {
            onResult(preloadedQuestions)
        } else {
            db.collection("assessment_questions").get()
                .addOnSuccessListener { snapshot ->
                    preloadedQuestions = snapshot
                    onResult(snapshot)
                }
                .addOnFailureListener { onResult(null) }
        }
    }

    fun turboPreloadAllCourses(ignoredCourses: List<Any>? = null) {
        if (hasTurboPreloaded) return
        hasTurboPreloaded = true

        preloadAssessmentQuestions()

        viewModelScope.launch(Dispatchers.IO) {
            db.collection("career_categories").get().addOnSuccessListener { catSnap ->
                catSnap.documents.forEach { catDoc ->
                    val catId = catDoc.id

                    if (rawBasicLessonsCache[catId] == null) {
                        db.collection("career_categories").document(catId)
                            .collection("lessons")
                            .get().addOnSuccessListener { snap ->
                                rawBasicLessonsCache[catId] = snap.documents.mapNotNull {
                                    it.toObject(LessonData::class.java)?.copy(id = it.id)
                                }.sortedBy { it.order }

                                if (currentCategory == catId) tryBuildUI()
                            }
                    }

                    db.collection("career_categories").document(catId).collection("careers").get().addOnSuccessListener { carSnap ->
                        carSnap.documents.forEach { carDoc ->
                            val carId = carDoc.id
                            val proKey = "${catId}_$carId"

                            if (rawProLessonsCache[proKey] == null) {
                                db.collection("career_categories").document(catId)
                                    .collection("careers").document(carId).collection("lessons")
                                    .get().addOnSuccessListener { snap ->
                                        rawProLessonsCache[proKey] = snap.documents.mapNotNull {
                                            it.toObject(LessonData::class.java)?.copy(id = it.id)
                                        }.sortedBy { it.order }

                                        if (currentCareer == carId) tryBuildUI()
                                    }
                            }
                        }
                    }
                }
            }
        }
    }

    fun startListeningToCurriculum(category: String, career: String) {
        val userId = auth.currentUser?.uid ?: return

        // If we are already listening to this exact course, just build UI and exit.
        if (currentCategory == category && currentCareer == career && userListener != null) {
            tryBuildUI()
            return
        }

        currentCategory = category
        currentCareer = career

        tryBuildUI()

        // 🛑 Kill the old listener completely before making a new one
        userListener?.remove()

        userListener = db.collection("users").document(userId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { document, error ->
                if (error != null) return@addSnapshotListener
                userDocumentSnapshot = document
                tryBuildUI()
            }

        fetchLessonsForCurrentCourse()
    }

    private fun fetchLessonsForCurrentCourse() {
        val category = currentCategory
        val career = currentCareer

        // 🛑 Strict Cleanup for lesson listeners
        basicListener?.remove()
        proListener?.remove()

        basicListener = db.collection("career_categories").document(category)
            .collection("lessons")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val finalBasic = snapshot.documents.mapNotNull {
                    it.toObject(LessonData::class.java)?.copy(id = it.id)
                }.sortedBy { it.order }

                rawBasicLessonsCache[category] = finalBasic
                tryBuildUI()
            }

        val proKey = "${category}_$career"

        proListener = db.collection("career_categories").document(category)
            .collection("careers").document(career).collection("lessons")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val finalPro = snapshot.documents.mapNotNull {
                    it.toObject(LessonData::class.java)?.copy(id = it.id)
                }.sortedBy { it.order }

                rawProLessonsCache[proKey] = finalPro
                tryBuildUI()
            }
    }

    // 🚀 THE MAGIC: A public function the Fragment can call to kill the listeners when it dies!
    fun removeListeners() {
        userListener?.remove()
        userListener = null

        basicListener?.remove()
        basicListener = null

        proListener?.remove()
        proListener = null
    }

    private fun tryBuildUI() {
        val category = currentCategory
        val career = currentCareer

        if (category.isEmpty() || career.isEmpty()) return

        val basic = rawBasicLessonsCache[category]
        val pro = rawProLessonsCache["${category}_$career"]
        val userDoc = userDocumentSnapshot

        if (basic != null && pro != null && userDoc != null) {
            buildAndPostUI(category, career, basic, pro)
        }
    }

    private fun buildAndPostUI(category: String, career: String, basicLessons: List<LessonData>, proLessons: List<LessonData>) {
        var basicCompletedIds = listOf<String>()
        var proCompletedIds = listOf<String>()

        try {
            userDocumentSnapshot?.let { doc ->
                if (doc.exists()) {
                    val progressMap = doc.get("progress") as? Map<String, Any>
                    val bigPicturesMap = progressMap?.get("big_pictures") as? Map<String, Any>
                    val categoryMap = bigPicturesMap?.get(category) as? Map<String, Any>
                    basicCompletedIds = categoryMap?.get("completedLessons") as? List<String> ?: emptyList()

                    val careersMap = progressMap?.get("careers") as? Map<String, Any>
                    val careerMap = careersMap?.get(career) as? Map<String, Any>
                    proCompletedIds = careerMap?.get("completedLessons") as? List<String> ?: emptyList()
                }
            }
        } catch (e: Exception) {
            Log.e("CourseViewModel", "Error parsing progress data safely", e)
        }

        val cachedBasicForCategory = localBasicCompletedCache[category] ?: emptySet()
        val proKey = "${category}_$career"
        val cachedProForCareer = localProCompletedCache[proKey] ?: emptySet()

        val finalBasicIds = (basicCompletedIds + cachedBasicForCategory).distinct()
        val finalProIds = (proCompletedIds + cachedProForCareer).distinct()

        val curriculumItems = buildCurriculumList(basicLessons, proLessons, finalBasicIds, finalProIds)
        updateCurriculum(category, career, curriculumItems)
        updateProgressFromList(curriculumItems)
    }

    private fun buildCurriculumList(
        basic: List<LessonData>, pro: List<LessonData>,
        basicCompletedIds: List<String>, proCompletedIds: List<String>
    ): List<CurriculumItem> {
        val curriculumItems = mutableListOf<CurriculumItem>()

        if (basic.isNotEmpty()) {
            curriculumItems.add(CurriculumItem.Header("Basic Lessons"))
            var nextBasicUnlocked = true
            for (lesson in basic) {
                val isCompleted = basicCompletedIds.contains(lesson.id)
                val isLocked = !isCompleted && !nextBasicUnlocked
                curriculumItems.add(CurriculumItem.Lesson(lesson, "basic", isCompleted, isLocked))
                nextBasicUnlocked = isCompleted
            }
        }

        if (pro.isNotEmpty()) {
            curriculumItems.add(CurriculumItem.Header("Professional Lessons"))
            val allBasicsCompleted = basic.isEmpty() || basic.all { basicCompletedIds.contains(it.id) }
            var nextProUnlocked = allBasicsCompleted
            for (lesson in pro) {
                val isCompleted = proCompletedIds.contains(lesson.id)
                val isLocked = !isCompleted && !nextProUnlocked
                curriculumItems.add(CurriculumItem.Lesson(lesson, "professional", isCompleted, isLocked))
                nextProUnlocked = isCompleted
            }
        }
        return curriculumItems
    }

    fun unlockNextLesson(lessonId: String, lessonType: String, category: String, career: String) {
        if (lessonType == "basic") {
            localBasicCompletedCache.getOrPut(category) { mutableSetOf() }.add(lessonId)
        } else {
            val proKey = "${category}_$career"
            localProCompletedCache.getOrPut(proKey) { mutableSetOf() }.add(lessonId)
        }

        val currentList = _curriculumLiveData.value?.toMutableList() ?: return

        currentList.forEachIndexed { index, item ->
            if (item is CurriculumItem.Lesson && item.lessonData.id == lessonId && item.type == lessonType) {
                currentList[index] = item.copy(isCompleted = true, isLocked = false)
            }
        }

        var unlockNext = false
        for (i in currentList.indices) {
            val item = currentList[i]
            if (item is CurriculumItem.Lesson) {
                if (unlockNext && !item.isCompleted) {
                    currentList[i] = item.copy(isLocked = false)
                    break
                }
                if (item.lessonData.id == lessonId && item.type == lessonType) {
                    unlockNext = true
                }
            }
        }

        _curriculumLiveData.value = currentList
        updateProgressFromList(currentList)
    }

    private fun updateProgressFromList(list: List<CurriculumItem>) {
        val lessons = list.filterIsInstance<CurriculumItem.Lesson>()
        val total = lessons.size
        val completed = lessons.count { it.isCompleted }
        _progressLiveData.value = if (total > 0) ((completed.toFloat() / total) * 100).toInt() else 0
    }

    override fun onCleared() {
        super.onCleared()
        removeListeners() // Keep it clean here too!
    }
}