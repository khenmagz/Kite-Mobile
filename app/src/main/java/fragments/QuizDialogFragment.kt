package fragments

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.example.kite.QuizQuestion
import com.example.kite.R

class QuizDialogFragment(
    private val questions: List<QuizQuestion>,
    private val lessonId: String,
    private val lessonType: String,
    private val orderIndex: Int,
    private val isFinalQuiz: Boolean, // 🔥 NEW
    private val category: String,     // 🔥 NEW
    private val career: String        // 🔥 NEW
) : DialogFragment() {

    private var currentQuestionIndex = 0
    private var score = 0
    private var startTimeMillis: Long = 0

    private lateinit var tvQuizTitle: TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var rgOptions: RadioGroup
    private lateinit var btnSubmitNext: Button

    private lateinit var rbOption0: RadioButton
    private lateinit var rbOption1: RadioButton
    private lateinit var rbOption2: RadioButton
    private lateinit var rbOption3: RadioButton

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_quiz_dialog, container, false)

        isCancelable = false
        startTimeMillis = System.currentTimeMillis()

        tvQuizTitle = view.findViewById(R.id.tvQuizTitle)
        tvQuestionText = view.findViewById(R.id.tvQuestionText)
        rgOptions = view.findViewById(R.id.rgOptions)
        btnSubmitNext = view.findViewById(R.id.btnSubmitNext)

        rbOption0 = view.findViewById(R.id.rbOption0)
        rbOption1 = view.findViewById(R.id.rbOption1)
        rbOption2 = view.findViewById(R.id.rbOption2)
        rbOption3 = view.findViewById(R.id.rbOption3)

        loadQuestion()

        btnSubmitNext.setOnClickListener { checkAnswerAndProceed() }
        return view
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun loadQuestion() {
        val q = questions[currentQuestionIndex]

        val quizType = if (isFinalQuiz) "Final Quiz" else "Checkpoint Quiz"
        tvQuizTitle.text = "$quizType (${currentQuestionIndex + 1}/${questions.size})"

        tvQuestionText.text = q.question

        rgOptions.clearCheck()
        for (i in 0 until rgOptions.childCount) {
            (rgOptions.getChildAt(i) as RadioButton).setTextColor(Color.parseColor("#4B5563"))
        }

        rbOption0.text = q.options.getOrNull(0) ?: ""
        rbOption1.text = q.options.getOrNull(1) ?: ""
        rbOption2.text = q.options.getOrNull(2) ?: ""
        rbOption3.text = q.options.getOrNull(3) ?: ""

        btnSubmitNext.text = "Submit Answer"
    }

    private fun checkAnswerAndProceed() {
        val selectedId = rgOptions.checkedRadioButtonId
        if (selectedId == -1) {
            Toast.makeText(requireContext(), "Please select an answer!", Toast.LENGTH_SHORT).show()
            return
        }

        val selectedIndex = rgOptions.indexOfChild(requireView().findViewById(selectedId))
        val q = questions[currentQuestionIndex]

        if (btnSubmitNext.text == "Submit Answer") {
            if (selectedIndex == q.correctIndex) {
                score++
                (rgOptions.getChildAt(selectedIndex) as RadioButton).setTextColor(Color.parseColor("#0F766E"))
                Toast.makeText(requireContext(), "Correct! 🎉", Toast.LENGTH_SHORT).show()
            } else {
                (rgOptions.getChildAt(selectedIndex) as RadioButton).setTextColor(Color.RED)
                (rgOptions.getChildAt(q.correctIndex) as RadioButton).setTextColor(Color.parseColor("#0F766E"))
                Toast.makeText(requireContext(), "Incorrect!", Toast.LENGTH_SHORT).show()
            }

            if (currentQuestionIndex < questions.size - 1) {
                btnSubmitNext.text = "Next Question"
            } else {
                btnSubmitNext.text = "Finish Quiz"
            }
        } else {
            currentQuestionIndex++
            if (currentQuestionIndex < questions.size) {
                loadQuestion()
            } else {
                finishQuizLogic()
            }
        }
    }

    private fun finishQuizLogic() {
        val passingScore = if (questions.size >= 10) 8 else 4
        val passed = score >= passingScore

        val elapsedMillis = System.currentTimeMillis() - startTimeMillis
        val seconds = (elapsedMillis / 1000) % 60
        val minutes = (elapsedMillis / (1000 * 60)) % 60
        val hours = (elapsedMillis / (1000 * 60 * 60)) % 24
        val timeSpentFormatted = String.format("%02d:%02d:%02d", hours, minutes, seconds)

        // 🔥 Added the new variables to the bundle
        parentFragmentManager.setFragmentResult("quiz_result_key", bundleOf(
            "passed" to passed,
            "lesson_id" to lessonId,
            "lesson_type" to lessonType,
            "order_index" to orderIndex,
            "score" to score,
            "total_questions" to questions.size,
            "time_spent" to timeSpentFormatted,
            "is_final_quiz" to isFinalQuiz,
            "category" to category,
            "career" to career
        ))
        dismiss()
    }
}