package fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.example.kite.R
import com.google.android.material.button.MaterialButton

class QuizResultDialogFragment : DialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_quiz_result_dialog, container, false)

        isCancelable = false

        val passed = arguments?.getBoolean(ARG_PASSED) ?: false
        val score = arguments?.getInt(ARG_SCORE) ?: 0
        val total = arguments?.getInt(ARG_TOTAL) ?: 0
        val timeSpent = arguments?.getString(ARG_TIME) ?: "00:00"

        val lessonId = arguments?.getString(ARG_LESSON_ID)
        val lessonType = arguments?.getString(ARG_LESSON_TYPE)
        val orderIndex = arguments?.getInt(ARG_ORDER_INDEX) ?: 0

        // 🔥 Get the new arguments
        val isFinalQuiz = arguments?.getBoolean(ARG_IS_FINAL) ?: false
        val categoryStr = arguments?.getString(ARG_CATEGORY) ?: ""
        val careerStr = arguments?.getString(ARG_CAREER) ?: ""

        val tvStatus = view.findViewById<TextView>(R.id.tvResultStatus)
        val tvCongratsMessage = view.findViewById<TextView>(R.id.tvCongratsMessage)
        val tvScore = view.findViewById<TextView>(R.id.tvScore)
        val tvTotal = view.findViewById<TextView>(R.id.tvTotalQuestions)
        val tvTime = view.findViewById<TextView>(R.id.tvTimeSpent)
        val btnAction = view.findViewById<MaterialButton>(R.id.btnResultAction)
        val ivIcon = view.findViewById<ImageView>(R.id.ivResultIcon)

        tvScore.text = "Your Score: $score"
        tvTotal.text = total.toString()
        tvTime.text = timeSpent

        if (passed) {
            tvStatus.text = "Quiz Completed!"
            tvStatus.setTextColor(android.graphics.Color.parseColor("#0F766E")) // Teal Text

            // Teal Background and White Font for Pass
            btnAction.text = "Next Lesson"
            btnAction.setBackgroundColor(android.graphics.Color.parseColor("#0F766E"))
            btnAction.setTextColor(android.graphics.Color.WHITE)

            // 🔥 REPLACE THIS WITH YOUR GREEN CHECK MARK ICON LATER
            // Using a default Android checkbox as a temporary placeholder
            ivIcon.setImageResource(R.drawable.ic_check)

            // Check if it's the final quiz to show the congratulatory message
            if (isFinalQuiz) {
                tvCongratsMessage.visibility = View.VISIBLE
                if (lessonType == "basic") {
                    val formattedCategory = formatStringName(categoryStr)
                    tvCongratsMessage.text = "You've completed $formattedCategory foundations!"
                } else {
                    val formattedCareer = formatStringName(careerStr)
                    tvCongratsMessage.text = "You've completed the $formattedCareer course!"
                }
            }

        } else {
            tvStatus.text = "Quiz Failed."
            tvStatus.setTextColor(android.graphics.Color.parseColor("#EF4444")) // Red Text

            // Red Background and White Font for Fail
            btnAction.text = "Try Again"
            btnAction.setBackgroundColor(android.graphics.Color.parseColor("#EF4444"))
            btnAction.setTextColor(android.graphics.Color.WHITE)

            tvCongratsMessage.visibility = View.GONE

            // 🔥 REPLACE THIS WITH YOUR RED X ICON LATER
            // Using a default Android clear/cancel icon as a temporary placeholder
            ivIcon.setImageResource(R.drawable.ic_wrong)
        }

        btnAction.setOnClickListener {
            parentFragmentManager.setFragmentResult(
                "quiz_result_action_key",
                Bundle().apply {
                    putBoolean("passed", passed)
                    putString("lesson_id", lessonId)
                    putString("lesson_type", lessonType)
                    putInt("order_index", orderIndex)
                }
            )
            dismiss()
        }

        return view
    }

    // Helper function to turn "mobile_developer" into "Mobile Developer"
    private fun formatStringName(name: String): String {
        return name.split("_").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog?.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    companion object {
        private const val ARG_PASSED = "passed"
        private const val ARG_SCORE = "score"
        private const val ARG_TOTAL = "total_questions"
        private const val ARG_TIME = "time_spent"
        private const val ARG_LESSON_ID = "lesson_id"
        private const val ARG_LESSON_TYPE = "lesson_type"
        private const val ARG_ORDER_INDEX = "order_index"
        private const val ARG_IS_FINAL = "is_final_quiz"
        private const val ARG_CATEGORY = "category"
        private const val ARG_CAREER = "career"

        @JvmStatic
        fun newInstance(passed: Boolean, score: Int, total: Int, time: String, lessonId: String?, lessonType: String?, orderIndex: Int, isFinalQuiz: Boolean, category: String, career: String) =
            QuizResultDialogFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_PASSED, passed)
                    putInt(ARG_SCORE, score)
                    putInt(ARG_TOTAL, total)
                    putString(ARG_TIME, time)
                    putString(ARG_LESSON_ID, lessonId)
                    putString(ARG_LESSON_TYPE, lessonType)
                    putInt(ARG_ORDER_INDEX, orderIndex)
                    putBoolean(ARG_IS_FINAL, isFinalQuiz)
                    putString(ARG_CATEGORY, category)
                    putString(ARG_CAREER, career)
                }
            }
    }
}