package fragments

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.kite.R

class AnalyzingFragment : Fragment() {

    private var primaryCategory: String = ""
    private var secondaryCategory: String = ""
    private var primaryPercent: Int = 0
    private var secondaryPercent: Int = 0

    private val handler = Handler(Looper.getMainLooper())
    private var dotRunnable: Runnable? = null
    private var pulseAnimator: ObjectAnimator? = null

    companion object {
        fun newInstance(
            primary: String,
            secondary: String,
            primaryPct: Int,
            secondaryPct: Int
        ): AnalyzingFragment {
            val fragment = AnalyzingFragment()
            val args = Bundle()
            args.putString("primaryCategory", primary)
            args.putString("secondaryCategory", secondary)
            args.putInt("primaryPercent", primaryPct)
            args.putInt("secondaryPercent", secondaryPct)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            primaryCategory = it.getString("primaryCategory") ?: ""
            secondaryCategory = it.getString("secondaryCategory") ?: ""
            primaryPercent = it.getInt("primaryPercent")
            secondaryPercent = it.getInt("secondaryPercent")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // 🔥 Now we are actually using your XML file!
        val view = inflater.inflate(R.layout.fragment_analyzing, container, false)
        val tvAnalyzing = view.findViewById<TextView>(R.id.tvAnalyzing)

        // 1. Setup the animated dots (...)
        var dotCount = 0
        dotRunnable = object : Runnable {
            override fun run() {
                dotCount = (dotCount + 1) % 4
                val dots = ".".repeat(dotCount)
                tvAnalyzing.text = "Analyzing your path$dots"
                handler.postDelayed(this, 400) // Update every 400ms
            }
        }
        handler.post(dotRunnable!!)

        // 2. Add a subtle pulsing fade effect to the text
        pulseAnimator = ObjectAnimator.ofFloat(tvAnalyzing, "alpha", 1f, 0.5f, 1f).apply {
            duration = 1200
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        // 3. Wait 2.5 seconds to let the user enjoy the animation, then navigate
        handler.postDelayed({
            navigateToResults()
        }, 2500)

        return view
    }

    private fun navigateToResults() {
        // Important: Stop the animations before navigating to prevent memory leaks
        dotRunnable?.let { handler.removeCallbacks(it) }
        pulseAnimator?.cancel()

        parentFragmentManager.beginTransaction()
            .replace(
                R.id.fragmentContainer,
                ResultFragment.newInstance(
                    primaryCategory,
                    secondaryCategory,
                    primaryPercent,
                    secondaryPercent
                )
            )
            .addToBackStack(null)
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        dotRunnable?.let { handler.removeCallbacks(it) }
        pulseAnimator?.cancel()
    }
}