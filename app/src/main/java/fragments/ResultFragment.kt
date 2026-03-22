package fragments

import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels // 🔥 ADDED THIS
import com.example.kite.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView

class ResultFragment : Fragment() {

    private lateinit var tvTitle: TextView
    private lateinit var tvTagline: TextView
    private lateinit var tvDescription: TextView
    private lateinit var tvNextStep: TextView
    private lateinit var tvMatchPercentage: TextView
    private lateinit var primaryProgress: ProgressBar

    private lateinit var secondaryCard: MaterialCardView
    private lateinit var tvSecondaryInterestTitle: TextView
    private lateinit var tvSecondaryInterestDesc: TextView

    private lateinit var btnDashboard: MaterialButton

    // 🔥 FIX: Use the ViewModel instead of a direct db reference
    private val mainViewModel: MainViewModel by activityViewModels()

    companion object {
        fun newInstance(primary: String, secondary: String, primaryPercent: Int, secondaryPercent: Int) =
            ResultFragment().apply {
                arguments = Bundle().apply {
                    putString("primary", primary)
                    putString("secondary", secondary)
                    putInt("primaryPercent", primaryPercent)
                    putInt("secondaryPercent", secondaryPercent)
                }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_result, container, false)

        tvTitle = view.findViewById(R.id.tvTitle)
        tvTagline = view.findViewById(R.id.tvTagline)
        tvDescription = view.findViewById(R.id.tvDescription)
        tvNextStep = view.findViewById(R.id.tvNextStep)
        tvMatchPercentage = view.findViewById(R.id.tvMatchPercentage)
        primaryProgress = view.findViewById(R.id.primaryProgress)

        secondaryCard = view.findViewById(R.id.secondaryInterestCard)
        tvSecondaryInterestTitle = view.findViewById(R.id.tvSecondaryInterestTitle)
        tvSecondaryInterestDesc = view.findViewById(R.id.tvSecondaryInterestDesc)

        btnDashboard = view.findViewById(R.id.btn_dashboard)

        // 1. Instantly grab the fresh results from the Assessment Fragment
        val primary = arguments?.getString("primary") ?: ""
        val secondary = arguments?.getString("secondary") ?: ""
        val primaryPercent = arguments?.getInt("primaryPercent") ?: 0
        val secondaryPercent = arguments?.getInt("secondaryPercent") ?: 0

        // 2. INSTANT UI UPDATE: Show the correct title and match percentage immediately
        tvTitle.text = primary.replaceFirstChar { it.uppercase() }
        tvMatchPercentage.text = "$primaryPercent% Match"
        tvDescription.text = "Loading path details..."

        // 3. Fetch the long descriptions (taglines, next steps) using the ViewModel
        loadCategory(primary, true, primaryPercent)

        if (secondary.isNotEmpty() && secondaryPercent < 100) {
            secondaryCard.visibility = View.VISIBLE
            loadCategory(secondary, false, secondaryPercent)
        } else {
            secondaryCard.visibility = View.GONE
        }

        btnDashboard.setOnClickListener {
            if (!isAdded) return@setOnClickListener

            parentFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        }

        return view
    }

    private fun loadCategory(category: String, isPrimary: Boolean, percent: Int) {
        if (category.isEmpty()) return

        mainViewModel.getCategoryData(category) { data ->
            if (!isAdded) return@getCategoryData

            if (data != null) {
                applyCategoryData(data, category, isPrimary, percent)
            } else {
                // Fallback: Try the capitalized version
                val capitalizedCategory = category.replaceFirstChar { it.uppercase() }
                mainViewModel.getCategoryData(capitalizedCategory) { capData ->
                    if (!isAdded) return@getCategoryData

                    if (capData != null) {
                        applyCategoryData(capData, capitalizedCategory, isPrimary, percent)
                    } else if (isPrimary) {
                        tvDescription.text = "Details for $category are currently unavailable."
                    }
                }
            }
        }
    }

    // 🔥 FIX: Read from Map instead of DocumentSnapshot
    private fun applyCategoryData(data: Map<String, Any>, categoryName: String, isPrimary: Boolean, percent: Int) {
        val title = data["title"] as? String ?: categoryName
        val tagline = data["tagline"] as? String ?: ""
        val description = data["description"] as? String ?: ""
        val nextStep = data["nextStep"] as? String ?: ""

        if (isPrimary) {
            // Keep the instant title if the database title is empty for some reason
            tvTitle.text = title.ifEmpty { tvTitle.text.toString() }
            tvTagline.text = tagline
            tvDescription.text = description
            tvNextStep.text = nextStep
            tvMatchPercentage.text = "$percent% Match"

            ObjectAnimator.ofInt(primaryProgress, "progress", 0, percent).apply {
                duration = 1200
                interpolator = DecelerateInterpolator()
                start()
            }
        } else {
            val secTitle = title.ifEmpty { "this path" }
            tvSecondaryInterestTitle.text = "You also show interest in ${secTitle.replaceFirstChar { it.uppercase() }}"
            tvSecondaryInterestDesc.text = "($percent% Match). This path might be a great alternative or a way to specialize your skills."
        }
    }
}