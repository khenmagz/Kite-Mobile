package fragments

import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.speech.tts.TextToSpeech // 🔥 Added TTS import
import android.util.Log // 🔥 Added Log import
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.kite.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView // 🔥 Added CardView import
import java.util.Locale // 🔥 Added Locale import

// 🔥 Added TextToSpeech.OnInitListener
class LessonDetailFragment : Fragment(), TextToSpeech.OnInitListener {

    private lateinit var btnCompleteLesson: MaterialButton
    private lateinit var btnSkipTimer: MaterialButton
    private var lessonTimer: CountDownTimer? = null

    // 🔥 Text To Speech Variables
    private var textToSpeech: TextToSpeech? = null
    private var isSpeaking = false

    private var lessonId = ""
    private var category = ""
    private var career = ""
    private var orderIndex = 0
    private var lessonType = "basic"
    private var isAlreadyCompleted = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_lesson_detail, container, false)

        btnCompleteLesson = view.findViewById(R.id.btnCompleteLesson)
        btnSkipTimer = view.findViewById(R.id.btnSkipTimer)
        val ivBack = view.findViewById<ImageView>(R.id.ivBack)
        val tvTitle = view.findViewById<TextView>(R.id.tvLessonDetailTitle)
        val tvContent = view.findViewById<TextView>(R.id.tvLessonDetailContent)
        val tvExamplesHeader = view.findViewById<TextView>(R.id.tvExamplesHeader)
        val tvExamples = view.findViewById<TextView>(R.id.tvLessonDetailExamples)

        // 🔥 Get TTS Views
        val btnReadAloud = view.findViewById<MaterialCardView>(R.id.btnReadAloud)
        val ivTtsIcon = view.findViewById<ImageView>(R.id.ivTtsIcon)

        // 🔥 Initialize TextToSpeech engine
        textToSpeech = TextToSpeech(requireContext(), this)

        // --- get arguments ---
        val title = arguments?.getString(ARG_TITLE) ?: ""
        val content = arguments?.getString(ARG_CONTENT) ?: ""
        val examples = arguments?.getStringArrayList(ARG_EXAMPLES) ?: arrayListOf()
        lessonId = arguments?.getString(ARG_LESSON_ID) ?: ""
        category = arguments?.getString(ARG_CATEGORY) ?: ""
        career = arguments?.getString(ARG_CAREER) ?: ""
        orderIndex = arguments?.getInt(ARG_ORDER_INDEX) ?: 0
        isAlreadyCompleted = arguments?.getBoolean(ARG_IS_COMPLETED) ?: false
        lessonType = arguments?.getString(ARG_LESSON_TYPE) ?: "basic"

        tvTitle.text = title
        tvContent.text = content.replace("\\n", "\n")

        if (examples.isEmpty()) {
            tvExamplesHeader.visibility = View.GONE
            tvExamples.visibility = View.GONE
        } else {
            tvExamples.text = examples.joinToString("\n\n") { "• $it" }
        }

        ivBack.setOnClickListener { parentFragmentManager.popBackStack() }

        if (isAlreadyCompleted) {
            btnCompleteLesson.text = "Return to Curriculum"
            btnCompleteLesson.setBackgroundColor(android.graphics.Color.parseColor("#9CA3AF"))
            btnCompleteLesson.isEnabled = true
            btnSkipTimer.visibility = View.GONE
        } else {
            startLessonTimer()
        }

        btnCompleteLesson.setOnClickListener {
            if (isAlreadyCompleted) {
                parentFragmentManager.popBackStack()
            } else {
                notifyLessonCompleted()
            }
        }

        btnSkipTimer.setOnClickListener {
            lessonTimer?.cancel()
            notifyLessonCompleted()
        }

        // 🔥 TTS Click Listener
        btnReadAloud.setOnClickListener {
            if (isSpeaking) {
                // Stop it from speaking
                textToSpeech?.stop()
                isSpeaking = false
                ivTtsIcon.setImageResource(android.R.drawable.ic_media_play)
            } else {
                // Build the text to read
                var textToRead = "${title}. ${content.replace("\\n", ". ")}."

                // Add examples if they exist
                if (examples.isNotEmpty()) {
                    textToRead += " Examples. " + examples.joinToString(". ")
                }

                // Start speaking
                textToSpeech?.speak(textToRead, TextToSpeech.QUEUE_FLUSH, null, "")
                isSpeaking = true
                ivTtsIcon.setImageResource(android.R.drawable.ic_media_pause)
            }
        }

        return view
    }

    // 🔥 Initialize the TTS Language
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = textToSpeech?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e("TTS", "Language not supported")
                Toast.makeText(requireContext(), "TTS not supported on this device", Toast.LENGTH_SHORT).show()
            }
        } else {
            Log.e("TTS", "Initialization failed")
        }
    }

    private fun startLessonTimer() {
        btnCompleteLesson.isEnabled = false
        btnCompleteLesson.setBackgroundColor(android.graphics.Color.parseColor("#E5E7EB"))
        btnCompleteLesson.setTextColor(android.graphics.Color.parseColor("#9CA3AF"))

        lessonTimer = object : CountDownTimer(15000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val secondsLeft = millisUntilFinished / 1000
                btnCompleteLesson.text = "Reading... (${secondsLeft}s)"

                if (secondsLeft <= 8 && btnSkipTimer.visibility == View.GONE) {
                    btnSkipTimer.visibility = View.VISIBLE
                }
            }
            override fun onFinish() {
                if (isAdded) {
                    btnCompleteLesson.isEnabled = true
                    btnCompleteLesson.text = "Complete Lesson"
                    btnCompleteLesson.setTextColor(Color.WHITE)
                    btnCompleteLesson.setBackgroundColor(android.graphics.Color.parseColor("#14B8A6"))
                    btnSkipTimer.visibility = View.GONE
                }
            }
        }.start()
    }

    private fun notifyLessonCompleted() {
        btnCompleteLesson.isEnabled = false
        btnCompleteLesson.text = "Completed!"
        btnCompleteLesson.setTextColor(Color.BLACK)
        btnCompleteLesson.setBackgroundColor(android.graphics.Color.parseColor("#9CA3AF"))
        btnSkipTimer.visibility = View.GONE

        parentFragmentManager.setFragmentResult(
            "lesson_request_key",
            Bundle().apply {
                putString("completed_lesson_id", lessonId)
                putString("lesson_type", lessonType)
                putInt("order_index", orderIndex)
            }
        )

        parentFragmentManager.executePendingTransactions()
        parentFragmentManager.popBackStack()

        Toast.makeText(requireContext(), "Lesson marked completed!", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        lessonTimer?.cancel()

        // 🔥 CRITICAL: Stop talking when the user leaves the page!
        if (textToSpeech != null) {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
    }

    companion object {
        private const val ARG_TITLE = "arg_title"
        private const val ARG_CONTENT = "arg_content"
        private const val ARG_EXAMPLES = "arg_examples"
        private const val ARG_LESSON_ID = "arg_lesson_id"
        private const val ARG_CATEGORY = "arg_category"
        private const val ARG_CAREER = "arg_career"
        private const val ARG_ORDER_INDEX = "arg_order_index"
        private const val ARG_IS_COMPLETED = "arg_is_completed"
        private const val ARG_LESSON_TYPE = "arg_lesson_type"

        fun newInstance(
            title: String,
            content: String,
            examples: ArrayList<String>,
            lessonId: String,
            category: String,
            career: String,
            orderIndex: Int,
            isCompleted: Boolean,
            lessonType: String
        ): LessonDetailFragment {
            val fragment = LessonDetailFragment()
            val args = Bundle()
            args.putString(ARG_TITLE, title)
            args.putString(ARG_CONTENT, content)
            args.putStringArrayList(ARG_EXAMPLES, examples)
            args.putString(ARG_LESSON_ID, lessonId)
            args.putString(ARG_CATEGORY, category)
            args.putString(ARG_CAREER, career)
            args.putInt(ARG_ORDER_INDEX, orderIndex)
            args.putBoolean(ARG_IS_COMPLETED, isCompleted)
            args.putString(ARG_LESSON_TYPE, lessonType)
            fragment.arguments = args
            return fragment
        }
    }
}