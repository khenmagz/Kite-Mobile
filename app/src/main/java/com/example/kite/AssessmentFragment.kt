package com.example.kite

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import fragments.AnalyzingFragment
import fragments.CourseViewModel
import fragments.ResultFragment
import kotlin.math.roundToInt

class AssessmentFragment : Fragment() {

    private lateinit var tvQuestion: TextView
    private lateinit var tvQuestionNumber: TextView
    private lateinit var tvInstructions: TextView
    private lateinit var answersContainer: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBack: View
    private lateinit var btnNext: Button // 🔥 Added Next Button

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val courseViewModel: CourseViewModel by activityViewModels()

    private var questionList = mutableListOf<Question>()
    private var currentQuestionIndex = 0

    private lateinit var backPressedCallback: OnBackPressedCallback

    private var scores = mutableMapOf(
        "healthcare" to 0,
        "technology" to 0,
        "business" to 0,
        "engineering" to 0,
        "communication" to 0
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_assessment, container, false)

        tvQuestion = view.findViewById(R.id.tvQuestion)
        tvQuestionNumber = view.findViewById(R.id.tvQuestionNumber)
        tvInstructions = view.findViewById(R.id.tvInstructions)
        answersContainer = view.findViewById(R.id.answersContainer)
        progressBar = view.findViewById(R.id.progressBar)
        btnBack = view.findViewById(R.id.btnBack)
        btnNext = view.findViewById(R.id.btnNext)

        currentQuestionIndex = 0
        questionList.clear()
        scores.keys.forEach { scores[it] = 0 }

        answersContainer.removeAllViews()
        tvQuestion.alpha = 1f
        answersContainer.alpha = 1f
        tvQuestion.text = "Loading fast..."
        tvQuestionNumber.text = "Please wait"
        tvInstructions.visibility = View.GONE

        backPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showExitConfirmationDialog()
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backPressedCallback)

        btnBack.setOnClickListener { showExitConfirmationDialog() }

        loadQuestions()

        return view
    }

    private fun showExitConfirmationDialog() {
        if (!isAdded) return
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_exit_confirmation, null)
        val builder = AlertDialog.Builder(requireContext())
        builder.setView(dialogView)

        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogView.findViewById<Button>(R.id.btnCancelExit).setOnClickListener { dialog.dismiss() }

        dialogView.findViewById<Button>(R.id.btnConfirmExit).setOnClickListener {
            dialog.dismiss()
            backPressedCallback.isEnabled = false
            parentFragmentManager.popBackStack()
        }

        dialog.show()
    }

    private fun loadQuestions() {
        if (questionList.isNotEmpty()) {
            showQuestion()
            return
        }

        courseViewModel.getAssessmentQuestionsInstantly { snapshot ->
            if (!isAdded) return@getAssessmentQuestionsInstantly

            if (snapshot != null && !snapshot.isEmpty) {
                parseAndShowQuestions(snapshot)
            } else {
                tvQuestion.text = "Error: Database is empty or network failed."
            }
        }
    }

    private fun parseAndShowQuestions(snapshot: com.google.firebase.firestore.QuerySnapshot) {
        questionList.clear()

        for (doc in snapshot.documents) {
            val questionText = doc.getString("text") ?: ""
            val answers = mutableListOf<Answer>()

            val optionsList = doc.get("options") as? List<*>
            optionsList?.forEach { option ->
                val optionMap = option as? Map<*, *>
                optionMap?.let {
                    val text = it["text"] as? String ?: ""
                    val value = it["value"] as? String ?: ""
                    val points = (it["points"] as? Long)?.toInt() ?: 0
                    answers.add(Answer(text, value, points))
                }
            }
            if (answers.isNotEmpty()) {
                questionList.add(Question(questionText, answers))
            }
        }

        if (questionList.isNotEmpty()) {
            showQuestion()
        } else {
            Toast.makeText(requireContext(), "No questions found!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showQuestion() {
        if (!isAdded) return
        if (currentQuestionIndex >= questionList.size) {
            saveResults()
            return
        }

        val question = questionList[currentQuestionIndex]
        tvQuestion.text = question.text
        tvQuestionNumber.text = "Question ${currentQuestionIndex + 1} of ${questionList.size}"
        tvInstructions.visibility = View.VISIBLE

        answersContainer.removeAllViews()

        // 🔥 STATE MANAGEMENT: Track which answers the user has tapped!
        val selectedAnswers = mutableSetOf<Answer>()

        // Reset Next Button state
        btnNext.isEnabled = false
        btnNext.alpha = 0.5f

        val scale = resources.displayMetrics.density
        val paddingPx = (16 * scale + 0.5f).toInt()
        val marginPx = (10 * scale + 0.5f).toInt()
        val cornerRadiusPx = 24f

        // Helper to update button colors
        fun updateButtonVisuals(btn: Button, isSelected: Boolean) {
            val shape = GradientDrawable()
            shape.shape = GradientDrawable.RECTANGLE
            shape.cornerRadius = cornerRadiusPx
            if (isSelected) {
                shape.setColor(Color.parseColor("#0B7A6D")) // Dark green
                btn.setTextColor(Color.WHITE)
            } else {
                shape.setColor(Color.WHITE)
                btn.setTextColor(Color.BLACK)
            }
            btn.background = shape
        }

        // Generate the option buttons
        question.answers.forEachIndexed { index, answer ->
            val btn = Button(requireContext())
            val letter = ('A' + index).toString()
            btn.text = "$letter. ${answer.text}"

            btn.isAllCaps = false
            btn.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            btn.setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
            btn.elevation = 6f

            updateButtonVisuals(btn, false)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, marginPx, 0, marginPx)
            btn.layoutParams = params

            // 🔥 SELECTION LOGIC
            btn.setOnClickListener {
                if (selectedAnswers.contains(answer)) {
                    // Deselect
                    selectedAnswers.remove(answer)
                    updateButtonVisuals(btn, false)
                } else {
                    // Try to select
                    if (selectedAnswers.size < 3) {
                        selectedAnswers.add(answer)
                        updateButtonVisuals(btn, true)
                    } else {
                        Toast.makeText(requireContext(), "You can only select up to 3 answers", Toast.LENGTH_SHORT).show()
                    }
                }

                // Unlock the next button if they have 2 or 3 selected
                val isValid = selectedAnswers.size in 2..3
                btnNext.isEnabled = isValid
                btnNext.alpha = if (isValid) 1.0f else 0.5f
            }

            answersContainer.addView(btn)
        }

        // 🔥 NEXT BUTTON ACTION
        btnNext.setOnClickListener {
            // 1. Lock the button so they don't double tap
            btnNext.isEnabled = false

            // 2. Add up the points from ALL selected answers!
            selectedAnswers.forEach { answer ->
                scores[answer.value] = (scores[answer.value] ?: 0) + answer.points
            }

            // 3. Animate to next question
            tvQuestion.animate().alpha(0f).setDuration(200).start()
            answersContainer.animate().alpha(0f).setDuration(200).withEndAction {
                currentQuestionIndex++
                updateProgress()
                showQuestion()

                if (currentQuestionIndex < questionList.size && isAdded) {
                    tvQuestion.animate().alpha(1f).setDuration(200).start()
                    answersContainer.animate().alpha(1f).setDuration(200).start()
                }
            }.start()
        }
    }

    private fun updateProgress() {
        val progress = ((currentQuestionIndex.toDouble() / questionList.size) * 100).toInt()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            progressBar.setProgress(progress, true)
        } else {
            progressBar.progress = progress
        }
    }

    private fun saveResults() {
        val user = auth.currentUser ?: return

        val formattedDate = java.text.SimpleDateFormat(
            "MMMM d, yyyy 'at' hh:mm:ss a z",
            java.util.Locale.getDefault()
        ).format(System.currentTimeMillis())

        val totalPoints = scores.values.sum()
        val finalResults = mutableMapOf<String, Int>()

        scores.forEach { (key, value) ->
            finalResults[key] = if (totalPoints == 0) 0 else ((value.toDouble() / totalPoints) * 100).roundToInt()
        }
        val sortedScores = finalResults.entries.sortedByDescending { it.value }

        val primaryCategory = sortedScores.getOrNull(0)?.key ?: ""
        val primaryPercent = sortedScores.getOrNull(0)?.value ?: 0
        val secondaryCategory = if (sortedScores.size > 1 && sortedScores[1].value > 0) sortedScores[1].key else ""
        val secondaryPercent = if (secondaryCategory.isNotEmpty()) sortedScores[1].value else 0

        val data = mapOf(
            "assessmentDate" to formattedDate,
            "assessmentResults" to finalResults,
            "hasTakenAssessment" to true,
            "topCareer" to primaryCategory,
            "secondaryCareer" to secondaryCategory
        )

        db.collection("users").document(user.uid).set(data, SetOptions.merge())

        openAnalyzingFragment(primaryCategory, secondaryCategory, primaryPercent, secondaryPercent)
    }

    private fun openResultFragment(primaryCategory: String, secondaryCategory: String, primaryPercent: Int, secondaryPercent: Int) {
        if (!isAdded) return
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, ResultFragment.newInstance(primaryCategory, secondaryCategory, primaryPercent, secondaryPercent))
            .addToBackStack(null)
            .commit()
    }

    private fun openAnalyzingFragment(primaryCategory: String, secondaryCategory: String, primaryPercent: Int, secondaryPercent: Int) {
        if (!isAdded) return
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, AnalyzingFragment.newInstance(primaryCategory, secondaryCategory, primaryPercent, secondaryPercent))
            .addToBackStack(null)
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
    }

    data class Question(val text: String, val answers: List<Answer>)
    data class Answer(val text: String, val value: String, val points: Int)
}