package fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.kite.CurriculumAdapter
import com.example.kite.CurriculumItem
import com.example.kite.QuizGenerator
import com.example.kite.QuizQuestion
import com.example.kite.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CurriculumFragment : Fragment() {

    private lateinit var rvCurriculum: RecyclerView
    private lateinit var pbCourseProgress: ProgressBar
    private lateinit var tvProgressPercent: TextView
    private lateinit var ivBack: ImageView

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var category: String = ""
    private var career: String = ""
    private var courseTitle: String = ""

    private var curriculumAdapter: CurriculumAdapter? = null

    private val courseViewModel: CourseViewModel by activityViewModels()
    private var isNavigatingBack = false

    private var currentCurriculum: List<CurriculumItem> = emptyList()
    private val pendingCompletedLessons = mutableSetOf<String>()
    private var pendingHighestIndex = -1
    private var pendingIsFinished = false
    private var pendingLessonType = "basic"
    private var hasPendingUpdates = false
    private lateinit var systemBackCallback: OnBackPressedCallback

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            category = it.getString(ARG_CATEGORY)?.lowercase()?.replace(" ", "_") ?: "technology"

            career = it.getString(ARG_CAREER)?.lowercase()
                ?.replace(" & ", " ")
                ?.replace(" ", "_")
                ?: "mobile_developer"

            courseTitle = it.getString(ARG_TITLE) ?: "Course Curriculum"
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_curriculum, container, false)
        rvCurriculum = view.findViewById(R.id.rvCurriculum)
        pbCourseProgress = view.findViewById(R.id.pbCourseProgress)
        tvProgressPercent = view.findViewById(R.id.tvProgressPercent)
        ivBack = view.findViewById(R.id.ivBackToCourses)
        val tvCourseMainTitle = view.findViewById<TextView>(R.id.tvCourseMainTitle)
        tvCourseMainTitle.text = courseTitle

        rvCurriculum.layoutManager = LinearLayoutManager(requireContext())
        curriculumAdapter = CurriculumAdapter(mutableListOf()) { clickedLesson ->
            openLessonDetail(clickedLesson)
        }
        rvCurriculum.adapter = curriculumAdapter

        ivBack.setOnClickListener { goBackToCourses() }

        return view
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        systemBackCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                goBackToCourses()
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, systemBackCallback)

        courseViewModel.curriculumLiveData.observe(viewLifecycleOwner) { list ->
            currentCurriculum = list
            curriculumAdapter?.updateItems(list)
        }
        courseViewModel.progressLiveData.observe(viewLifecycleOwner) { percent ->
            pbCourseProgress.progress = percent
            tvProgressPercent.text = "$percent%"
        }

        // 1. Listen for when they click "Finish" inside a Lesson
        parentFragmentManager.setFragmentResultListener(
            "lesson_request_key",
            viewLifecycleOwner
        ) { _, bundle ->
            val lessonId = bundle.getString("completed_lesson_id") ?: return@setFragmentResultListener
            val lessonType = bundle.getString("lesson_type") ?: return@setFragmentResultListener
            val orderIndex = bundle.getInt("order_index", 0)

            // 🔥 FIX: Filter to get ONLY lessons of the same type ("basic" or "professional")
            val lessonsOfSameType = currentCurriculum
                .filterIsInstance<CurriculumItem.Lesson>()
                .filter { it.type == lessonType }

            // Find the highest order number in this specific category
            val maxOrderIndex = lessonsOfSameType.maxOfOrNull { it.lessonData.order } ?: 0

            val isLastLesson = (orderIndex == maxOrderIndex)

            // 🔥 FIX: Trigger if it's a multiple of 5 OR the absolutely final lesson
            if (orderIndex % 5 == 0 || isLastLesson) {
                triggerAIQuiz(orderIndex, lessonId, lessonType)
            } else {
                // Normal lesson? Unlock it safely right away.
                completeLessonSafely(lessonId, lessonType, orderIndex)
            }
        }

        // 2. Listen for the AI Quiz to finish grading them!
        parentFragmentManager.setFragmentResultListener(
            "quiz_result_key",
            viewLifecycleOwner
        ) { _, bundle ->
            val passed = bundle.getBoolean("passed")

            if (passed) {
                // They passed! Now we finally unlock the lesson and save.
                val lessonId = bundle.getString("lesson_id")!!
                val lessonType = bundle.getString("lesson_type")!!
                val orderIndex = bundle.getInt("order_index")

                completeLessonSafely(lessonId, lessonType, orderIndex)
                saveBulkProgress() // Save to Firebase immediately
            } else {
                // They failed! We do NOTHING. Their progress vanishes.
                Log.d("QuizDebug", "Student failed. Progress discarded.")
            }
        }

        courseViewModel.startListeningToCurriculum(category, career)
    }

    // Helper function to safely unlock lessons only when allowed
    private fun completeLessonSafely(lessonId: String, lessonType: String, orderIndex: Int) {
        courseViewModel.unlockNextLesson(lessonId, lessonType, category, career)
        pendingCompletedLessons.add(lessonId)
        if (orderIndex > pendingHighestIndex) {
            pendingHighestIndex = orderIndex
        }
        pendingLessonType = lessonType
        pendingIsFinished = checkIfCourseIsFinished()
        hasPendingUpdates = true
    }

    private fun triggerAIQuiz(currentOrderIndex: Int, lessonId: String, lessonType: String) {
        // 🔥 FIX: Only read text from the same section so AI doesn't mix Basic and Pro
        val lessonsOfSameType = currentCurriculum
            .filterIsInstance<CurriculumItem.Lesson>()
            .filter { it.type == lessonType }

        val startIndex = maxOf(0, currentOrderIndex - 5)

        val lessonsToRead = lessonsOfSameType.filter {
            it.lessonData.order in (startIndex + 1)..currentOrderIndex
        }.map { it.lessonData.content }

        if (lessonsToRead.isEmpty()) return

        val loadingDialog = LoadingAiDialogFragment()
        loadingDialog.show(parentFragmentManager, "LOADING_AI_DIALOG")

        lifecycleScope.launch(Dispatchers.IO) {
            val generatedQuiz = QuizGenerator.generateCheckpointQuiz(lessonsToRead)
            withContext(Dispatchers.Main) {
                loadingDialog.dismiss()
                if (generatedQuiz.isNotEmpty()) {
                    showQuizDialog(generatedQuiz, lessonId, lessonType, currentOrderIndex)
                } else {
                    Toast.makeText(requireContext(), "AI failed to generate quiz.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showQuizDialog(questions: List<QuizQuestion>, lessonId: String, lessonType: String, orderIndex: Int) {
        val quizDialog = QuizDialogFragment(questions, lessonId, lessonType, orderIndex)
        quizDialog.show(parentFragmentManager, "AI_QUIZ_DIALOG")
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (::systemBackCallback.isInitialized) {
            systemBackCallback.isEnabled = !hidden
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        saveBulkProgress()
    }

    private fun goBackToCourses() {
        if (isNavigatingBack) return
        isNavigatingBack = true
        saveBulkProgress()
        requireActivity().supportFragmentManager.popBackStack()
    }

    private fun openLessonDetail(clickedLesson: CurriculumItem.Lesson) {
        val detailFragment = LessonDetailFragment.newInstance(
            title = clickedLesson.lessonData.title,
            content = clickedLesson.lessonData.content,
            examples = ArrayList(clickedLesson.lessonData.examples),
            lessonId = clickedLesson.lessonData.id,
            category = category,
            career = career,
            orderIndex = clickedLesson.lessonData.order,
            isCompleted = clickedLesson.isCompleted,
            lessonType = clickedLesson.type
        )

        requireActivity().supportFragmentManager.beginTransaction()
            .hide(this)
            .add(R.id.fragmentContainer, detailFragment)
            .addToBackStack(null)
            .commit()
    }

    private fun checkIfCourseIsFinished(): Boolean {
        val allLessons = currentCurriculum.filterIsInstance<CurriculumItem.Lesson>()
        val totalCount = allLessons.size
        if (totalCount == 0) return false
        val alreadyCompletedIds = allLessons.filter { it.isCompleted }.map { it.lessonData.id }.toSet()
        val combinedCompletedIds = alreadyCompletedIds + pendingCompletedLessons
        return combinedCompletedIds.size >= totalCount
    }

    private fun saveBulkProgress() {
        if (!hasPendingUpdates || pendingCompletedLessons.isEmpty()) return
        val userId = auth.currentUser?.uid ?: return
        val userRef = db.collection("users").document(userId)
        val basePath = if (pendingLessonType == "basic") {
            "progress.big_pictures.$category"
        } else {
            "progress.careers.$career"
        }
        val completedLessonsArray = pendingCompletedLessons.toTypedArray()
        val updates = mapOf(
            "$basePath.completedLessons" to FieldValue.arrayUnion(*completedLessonsArray),
            "$basePath.lastAccessedIndex" to pendingHighestIndex,
            "$basePath.isFinished" to pendingIsFinished,
            "$basePath.lastUpdated" to System.currentTimeMillis()
        )
        hasPendingUpdates = false
        pendingCompletedLessons.clear()
        userRef.update(updates)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    userRef.set(mapOf("progress" to emptyMap<String, Any>()), SetOptions.merge())
                        .addOnSuccessListener { userRef.update(updates) }
                }
            }
    }

    companion object {
        private const val ARG_CATEGORY = "arg_category"
        private const val ARG_CAREER = "arg_career"
        private const val ARG_TITLE = "arg_title"
        fun newInstance(category: String, career: String, title: String) = CurriculumFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_CATEGORY, category)
                putString(ARG_CAREER, career)
                putString(ARG_TITLE, title)
            }
        }
    }
}