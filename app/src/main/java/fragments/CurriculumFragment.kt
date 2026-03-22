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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    private var pendingCertificateData: Map<String, String>? = null

    private var curriculumAdapter: CurriculumAdapter? = null

    private val courseViewModel: CourseViewModel by activityViewModels()
    private val mainViewModel: MainViewModel by activityViewModels()
    private var isNavigatingBack = false

    private var currentCurriculum: List<CurriculumItem> = emptyList()

    private val pendingBasicLessons = mutableSetOf<String>()
    private val pendingProLessons = mutableSetOf<String>()
    private var pendingBasicHighestIndex = -1
    private var pendingProHighestIndex = -1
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

            if (career == "medical_technology") {
                career = "medical_technologist"
            }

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
        Log.d("FirebaseDebug", "Searching for Category: '$category' | Career: '$career'")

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

            val lessonsOfSameType = currentCurriculum
                .filterIsInstance<CurriculumItem.Lesson>()
                .filter { it.type == lessonType }

            val maxOrderIndex = lessonsOfSameType.maxOfOrNull { it.lessonData.order } ?: 0

            val halfwayIndex = maxOrderIndex / 2
            val isLastLesson = (orderIndex == maxOrderIndex)
            val isCheckpointLesson = (orderIndex == halfwayIndex)

            // Trigger AI Quiz if it is the halfway checkpoint OR the very last lesson
            if (isCheckpointLesson || isLastLesson) {
                triggerAIQuiz(orderIndex, lessonId, lessonType, isFinalQuiz = isLastLesson, halfwayIndex = halfwayIndex)
            } else {
                completeLessonSafely(lessonId, lessonType, orderIndex)
            }
        }

        // 🔥 UPDATED: Listen for the Quiz ending and pop the beautiful Modal!
        parentFragmentManager.setFragmentResultListener(
            "quiz_result_key",
            viewLifecycleOwner
        ) { _, bundle ->
            val passed = bundle.getBoolean("passed")
            val lessonId = bundle.getString("lesson_id")
            val lessonType = bundle.getString("lesson_type")
            val orderIndex = bundle.getInt("order_index", 0)

            val score = bundle.getInt("score", 0)
            val totalQuestions = bundle.getInt("total_questions", 0)
            val timeSpent = bundle.getString("time_spent", "00:00")

            // 🔥 Catch the new data!
            val isFinalQuiz = bundle.getBoolean("is_final_quiz", false)
            val categoryStr = bundle.getString("category", "")
            val careerStr = bundle.getString("career", "")

            // Pass EVERYTHING into the Modal
            val resultDialog = QuizResultDialogFragment.newInstance(
                passed, score, totalQuestions, timeSpent, lessonId, lessonType, orderIndex, isFinalQuiz, categoryStr, careerStr
            )
            resultDialog.show(parentFragmentManager, "QUIZ_RESULT_MODAL")
        }

        // 🔥 UPDATED: Listen for when they actually click the button inside the Modal
        parentFragmentManager.setFragmentResultListener(
            "quiz_result_action_key",
            viewLifecycleOwner
        ) { _, bundle ->
            val passed = bundle.getBoolean("passed")
            if (passed) {
                val lessonId = bundle.getString("lesson_id") ?: return@setFragmentResultListener
                val lessonType = bundle.getString("lesson_type") ?: return@setFragmentResultListener
                val orderIndex = bundle.getInt("order_index")

                // NOW we unlock the next lesson
                completeLessonSafely(lessonId, lessonType, orderIndex)

                // 🔥 NEW LOGIC: Check if this was the final quiz for this section
                val maxOrderIndex = currentCurriculum
                    .filterIsInstance<CurriculumItem.Lesson>()
                    .filter { it.type == lessonType }
                    .maxOfOrNull { it.lessonData.order } ?: 0

                if (orderIndex == maxOrderIndex) {
                    // 1. Get the formatted details from ViewModel
                    val certData = mainViewModel.getCertificateDetails(courseTitle, category, lessonType)

                    // 2. Queue the certificate in memory so saveBulkProgress will catch it later!
                    pendingCertificateData = certData
                    hasPendingUpdates = true

                    val userId = auth.currentUser?.uid ?: "UNKNOWN"
                    val userName = auth.currentUser?.displayName ?: "KITE Student"

                    // 3. BOOM! Trigger the Trophy Reveal instantly with the data
                    val revealDialog = CertificateRevealDialogFragment.newInstance(
                        studentName = userName,
                        kiteId = userId,
                        courseTitle = certData["courseName"]!!,
                        dateEarned = certData["dateEarned"]!!
                    )
                    revealDialog.show(parentFragmentManager, "CERT_REVEAL_DIALOG")
                }
            } else {
                Log.d("QuizDebug", "Student clicked Try Again. Progress discarded.")
            }
        } // <--- THIS WAS THE MISSING BRACKET THAT BROKE EVERYTHING!

        courseViewModel.startListeningToCurriculum(category, career)
    }

    private fun completeLessonSafely(lessonId: String, lessonType: String, orderIndex: Int) {
        courseViewModel.unlockNextLesson(lessonId, lessonType, category, career)

        if (lessonType == "basic") {
            pendingBasicLessons.add(lessonId)
            if (orderIndex > pendingBasicHighestIndex) pendingBasicHighestIndex = orderIndex
        } else {
            pendingProLessons.add(lessonId)
            if (orderIndex > pendingProHighestIndex) pendingProHighestIndex = orderIndex
        }

        hasPendingUpdates = true
    }

    private fun triggerAIQuiz(currentOrderIndex: Int, lessonId: String, lessonType: String, isFinalQuiz: Boolean, halfwayIndex: Int) {
        val lessonsOfSameType = currentCurriculum
            .filterIsInstance<CurriculumItem.Lesson>()
            .filter { it.type == lessonType }

        val startIndex = if (isFinalQuiz) halfwayIndex + 1 else 1

        val lessonsToRead = lessonsOfSameType.filter {
            it.lessonData.order in startIndex..currentOrderIndex
        }.map { it.lessonData.content }

        if (lessonsToRead.isEmpty()) return

        val loadingDialog = LoadingAiDialogFragment()
        loadingDialog.show(parentFragmentManager, "LOADING_AI_DIALOG")

        lifecycleScope.launch(Dispatchers.IO) {
            val generatedQuiz = QuizGenerator.generateCheckpointQuiz(lessonsToRead, isFinalQuiz)
            withContext(Dispatchers.Main) {
                loadingDialog.dismiss()
                if (generatedQuiz.isNotEmpty()) {
                    // 🔥 UPDATED: Now passing isFinalQuiz, category, and career!
                    showQuizDialog(generatedQuiz, lessonId, lessonType, currentOrderIndex, isFinalQuiz)
                } else {
                    Toast.makeText(requireContext(), "AI failed to generate quiz.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showQuizDialog(questions: List<QuizQuestion>, lessonId: String, lessonType: String, orderIndex: Int, isFinalQuiz: Boolean) {
        // 🔥 UPDATED constructor call
        val quizDialog = QuizDialogFragment(questions, lessonId, lessonType, orderIndex, isFinalQuiz, category, career)
        quizDialog.show(parentFragmentManager, "AI_QUIZ_DIALOG")
    }


    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (::systemBackCallback.isInitialized) {
            systemBackCallback.isEnabled = !hidden
        }
    }

    override fun onStop() {
        super.onStop()
        saveBulkProgress()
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

    private fun checkIfCourseIsFinished(lessonType: String): Boolean {
        val lessonsOfSameType = currentCurriculum
            .filterIsInstance<CurriculumItem.Lesson>()
            .filter { it.type == lessonType }

        val totalCount = lessonsOfSameType.size
        if (totalCount == 0) return false

        val alreadyCompletedIds = lessonsOfSameType.filter { it.isCompleted }.map { it.lessonData.id }.toSet()
        val pendingSet = if (lessonType == "basic") pendingBasicLessons else pendingProLessons
        val combinedCompletedIds = alreadyCompletedIds + pendingSet

        return combinedCompletedIds.size >= totalCount
    }

    private fun saveBulkProgress() {
        if (!hasPendingUpdates) return

        val dateFormat = SimpleDateFormat("MMMM dd, yyyy 'at' hh:mm:ss a zzzz", Locale.getDefault())
        val formattedDate = dateFormat.format(Date())

        val updates = mutableMapOf<String, Any>()

        if (pendingBasicLessons.isNotEmpty()) {
            val basePath = "progress.big_pictures.$category"
            updates["$basePath.completedLessons"] = FieldValue.arrayUnion(*pendingBasicLessons.toTypedArray())
            updates["$basePath.lastAccessedIndex"] = pendingBasicHighestIndex
            updates["$basePath.lastUpdated"] = formattedDate
            updates["$basePath.isFinished"] = checkIfCourseIsFinished("basic")
        }

        if (pendingProLessons.isNotEmpty()) {
            val basePath = "progress.careers.$career"
            updates["$basePath.completedLessons"] = FieldValue.arrayUnion(*pendingProLessons.toTypedArray())
            updates["$basePath.lastAccessedIndex"] = pendingProHighestIndex
            updates["$basePath.lastUpdated"] = formattedDate
            updates["$basePath.isFinished"] = checkIfCourseIsFinished("professional")
        }

        pendingCertificateData?.let { cert ->
            updates["earnedCertificates"] = FieldValue.arrayUnion(cert)
        }

        if (updates.isEmpty()) return

        hasPendingUpdates = false
        pendingBasicLessons.clear()
        pendingProLessons.clear()
        pendingCertificateData = null

        mainViewModel.saveBulkProgressUpdates(updates)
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