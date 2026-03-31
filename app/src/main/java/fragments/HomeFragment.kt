package fragments

import android.animation.ObjectAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.kite.AssessmentFragment
import com.example.kite.R
import com.google.ai.client.generativeai.GenerativeModel
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.imageview.ShapeableImageView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class HomeFragment : Fragment() {

    private lateinit var tvGreeting: TextView
    private lateinit var btnAssessment: Button
    private lateinit var homeAvatarContainer: FrameLayout
    private lateinit var homeAvatarLetterTv: TextView
    private lateinit var homeIvProfilePic: ShapeableImageView

    private lateinit var shimmerHomeLayout: com.facebook.shimmer.ShimmerFrameLayout
    private lateinit var mainContentContainer: LinearLayout

    private lateinit var layoutEmptyState: LinearLayout
    private lateinit var layoutResultState: LinearLayout
    private lateinit var tvHomeTitle: TextView
    private lateinit var tvHomeTagline: TextView
    private lateinit var tvHomeDescription: TextView
    private lateinit var tvHomeMatchPercentage: TextView
    private lateinit var homeProgress: ProgressBar
    private lateinit var btnExplorePath: MaterialButton
    private lateinit var btnRetakeAssessment: MaterialButton

    private lateinit var cardAiInsight: MaterialCardView
    private lateinit var aiLoadingProgress: ProgressBar
    private lateinit var tvAiInsightContent: TextView

    private val mainViewModel: MainViewModel by activityViewModels()
    private val courseViewModel: CourseViewModel by activityViewModels()

    private var cachedInsight: String? = null
    private var currentCareerForInsight: String? = null
    private var loadedCareerId: String? = null

    // 🔥 NEW: The Optimistic Shield. This remembers what we expect to load.
    private var expectedOptimisticCareer: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 🔥 NEW: Listen for the instant result from the Assessment/Result Fragment!
        parentFragmentManager.setFragmentResultListener("assessment_result", this) { _, bundle ->
            val newCareer = bundle.getString("topCareer") ?: return@setFragmentResultListener
            val newPercent = bundle.getInt("matchPercentage", 0)

            // 1. Raise the shield! Ignore old Firebase data.
            expectedOptimisticCareer = newCareer

            // 2. Clear out the old AI and UI cache
            cachedInsight = null
            currentCareerForInsight = null
            loadedCareerId = null

            // 3. Throw up the loading shimmer instantly
            layoutResultState.visibility = View.GONE
            shimmerHomeLayout.visibility = View.VISIBLE
            shimmerHomeLayout.startShimmer()
            mainContentContainer.visibility = View.GONE

            // 4. Instantly load the new category details!
            loadCategoryDetails(newCareer, newPercent)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)

        tvGreeting = view.findViewById(R.id.tvGreeting)
        homeAvatarContainer = view.findViewById(R.id.homeAvatarContainer)
        homeAvatarLetterTv = view.findViewById(R.id.homeAvatarLetterTv)
        homeIvProfilePic = view.findViewById(R.id.homeIvProfilePic)

        shimmerHomeLayout = view.findViewById(R.id.shimmerHomeLayout)
        mainContentContainer = view.findViewById(R.id.mainContentContainer)

        layoutEmptyState = view.findViewById(R.id.layoutEmptyState)
        layoutResultState = view.findViewById(R.id.layoutResultState)
        btnAssessment = view.findViewById(R.id.btnAssessment)
        tvHomeTitle = view.findViewById(R.id.tvHomeTitle)
        tvHomeTagline = view.findViewById(R.id.tvHomeTagline)
        tvHomeDescription = view.findViewById(R.id.tvHomeDescription)
        tvHomeMatchPercentage = view.findViewById(R.id.tvHomeMatchPercentage)
        homeProgress = view.findViewById(R.id.homeProgress)
        btnExplorePath = view.findViewById(R.id.btnExplorePath)
        btnRetakeAssessment = view.findViewById(R.id.btnRetakeAssessment)

        cardAiInsight = view.findViewById(R.id.cardAiInsight)
        aiLoadingProgress = view.findViewById(R.id.aiLoadingProgress)
        tvAiInsightContent = view.findViewById(R.id.tvAiInsightContent)

        shimmerHomeLayout.startShimmer()

        btnAssessment.setOnClickListener { openAssessmentFragment() }
        btnRetakeAssessment.setOnClickListener { showRetakeDialog() }

        btnExplorePath.setOnClickListener {
            val bottomNav = requireActivity().findViewById<BottomNavigationView>(R.id.bottomNavigation)
            bottomNav.selectedItemId = R.id.nav_courses
        }

        mainViewModel.startUserListener()

        mainViewModel.userData.observe(viewLifecycleOwner) { data ->
            applyUserDataToUI(data)
        }

        mainViewModel.loadCoursesIfNeeded()

        mainViewModel.coursesLiveData.observe(viewLifecycleOwner, object : Observer<List<Career>> {
            override fun onChanged(courses: List<Career>) {
                if (courses.isNotEmpty()) {
                    courseViewModel.turboPreloadAllCourses(courses)
                    mainViewModel.coursesLiveData.removeObserver(this)
                }
            }
        })

        return view
    }

    private fun applyUserDataToUI(data: Map<String, Any>) {
        val displayName = data["displayName"] as? String ?: "User"
        val firstName = displayName.split(" ").firstOrNull() ?: "User"
        val finalName = if (firstName.isBlank()) "User" else firstName
        val photoUrl = data["photoUrl"] as? String

        tvGreeting.text = "Hello, $finalName"
        setupAvatar(finalName, photoUrl)

        val topCareer = data["topCareer"] as? String ?: ""
        val resultsMap = data["assessmentResults"] as? Map<String, Number>

        // 🔥 THE SHIELD: If we are expecting a new career from a retake,
        // ignore Firebase until it catches up and sends the correct new career!
        if (expectedOptimisticCareer != null && topCareer != expectedOptimisticCareer) {
            return // Skip UI update, let the shimmer keep spinning!
        } else if (topCareer == expectedOptimisticCareer) {
            // Firebase finally caught up! Drop the shield.
            expectedOptimisticCareer = null
        }

        if (layoutResultState.visibility == View.VISIBLE && loadedCareerId == topCareer) {
            shimmerHomeLayout.stopShimmer()
            shimmerHomeLayout.visibility = View.GONE
            mainContentContainer.visibility = View.VISIBLE
            return
        }

        if (topCareer.isNotEmpty() && resultsMap != null) {
            val percent = resultsMap[topCareer]?.toInt() ?: 0
            loadCategoryDetails(topCareer, percent)
        } else {
            showEmptyState()
        }
    }

    private fun showRetakeDialog() {
        if (!isAdded) return

        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_retake_confirmation, null)
        val builder = android.app.AlertDialog.Builder(requireContext())
        builder.setView(dialogView)

        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))

        dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancelRetake).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnConfirmRetake).setOnClickListener {
            dialog.dismiss()

            cachedInsight = null
            currentCareerForInsight = null
            loadedCareerId = null

            parentFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, AssessmentFragment())
                .addToBackStack(null)
                .commit()
        }

        dialog.show()
    }

    private fun loadCategoryDetails(category: String, percent: Int) {
        mainViewModel.getCategoryData(category) { data ->
            if (!isAdded || data == null) {
                showEmptyState()
                return@getCategoryData
            }
            loadedCareerId = category
            applyCategoryDataToUI(data, percent, category)
        }
    }

    private fun applyCategoryDataToUI(data: Map<String, Any>, percent: Int, fallbackCategory: String) {
        shimmerHomeLayout.stopShimmer()
        shimmerHomeLayout.visibility = View.GONE
        mainContentContainer.visibility = View.VISIBLE

        layoutEmptyState.visibility = View.GONE
        layoutResultState.visibility = View.VISIBLE

        val categoryTitle = data["title"] as? String ?: fallbackCategory

        tvHomeTitle.text = categoryTitle
        tvHomeTagline.text = data["tagline"] as? String ?: ""
        tvHomeDescription.text = data["description"] as? String ?: ""
        tvHomeMatchPercentage.text = "$percent%"

        ObjectAnimator.ofInt(homeProgress, "progress", 0, percent).apply {
            duration = 1000
            interpolator = DecelerateInterpolator()
            start()
        }

        generateAIInsight(categoryTitle)
    }

    private fun generateAIInsight(careerName: String) {
        if (cachedInsight != null && currentCareerForInsight == careerName) {
            cardAiInsight.visibility = View.VISIBLE
            aiLoadingProgress.visibility = View.GONE
            tvAiInsightContent.text = cachedInsight
            tvAiInsightContent.visibility = View.VISIBLE
            return
        }

        currentCareerForInsight = careerName
        cardAiInsight.visibility = View.VISIBLE
        aiLoadingProgress.visibility = View.VISIBLE
        tvAiInsightContent.visibility = View.GONE

        val apiKey = "AIzaSyClyTZjnQkgxTGINxMEFwdys3OAGEuc39c"

        val generativeModel = GenerativeModel(
            modelName = "gemini-2.5-flash",
            apiKey = apiKey
        )

        val prompt = """
            You are an expert career counselor. The user just took an assessment and got '$careerName' as their top career match. 
            Provide a short, inspiring 2-sentence paragraph explaining why this path is exciting, followed by one quick, actionable tip to get started. 
            Keep it professional, encouraging, and strict maximum of 50 words. Do not use markdown or bold text.
        """.trimIndent()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = generativeModel.generateContent(prompt)
                val finalInsight = response.text?.trim() ?: "You have a natural aptitude for $careerName! We recommend exploring courses in this field."

                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        cachedInsight = finalInsight
                        aiLoadingProgress.visibility = View.GONE
                        tvAiInsightContent.text = cachedInsight
                        tvAiInsightContent.visibility = View.VISIBLE
                    }
                }
            } catch (e: Exception) {
                Log.e("HomeFragment", "AI Insight failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    if (isAdded) {
                        val fallback = "You have a natural aptitude for $careerName! We recommend exploring courses in this field to start building your foundational skills."
                        cachedInsight = fallback
                        aiLoadingProgress.visibility = View.GONE
                        tvAiInsightContent.text = cachedInsight
                        tvAiInsightContent.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun showEmptyState() {
        shimmerHomeLayout.stopShimmer()
        shimmerHomeLayout.visibility = View.GONE
        mainContentContainer.visibility = View.VISIBLE

        layoutResultState.visibility = View.GONE
        layoutEmptyState.visibility = View.VISIBLE
        cardAiInsight.visibility = View.GONE
    }

    private fun setupAvatar(name: String, photoUrl: String?) {
        if (!photoUrl.isNullOrEmpty()) {
            homeIvProfilePic.visibility = View.VISIBLE
            homeAvatarLetterTv.visibility = View.GONE

            val currentLoadedUrl = homeIvProfilePic.getTag(R.id.homeIvProfilePic) as? String
            if (currentLoadedUrl != photoUrl && isAdded) {
                Glide.with(requireContext()).load(photoUrl).into(homeIvProfilePic)
                homeIvProfilePic.setTag(R.id.homeIvProfilePic, photoUrl)
            }
        } else {
            homeIvProfilePic.visibility = View.GONE
            homeAvatarLetterTv.visibility = View.VISIBLE
            val colorHex = AppCache.getAvatarColorHex(name)
            homeAvatarLetterTv.text = name.firstOrNull()?.uppercase() ?: "U"
            homeAvatarContainer.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor(colorHex))
            homeIvProfilePic.setTag(R.id.homeIvProfilePic, null)
        }
    }

    private fun openAssessmentFragment() {
        parentFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, AssessmentFragment())
            .addToBackStack(null)
            .commit()
    }

    object AppCache {
        fun getAvatarColorHex(name: String): String {
            val colors = listOf("#F44336","#E91E63","#9C27B0","#673AB7","#3F51B5","#2196F3","#00BCD4","#009688","#4CAF50","#FF9800","#FF5722")
            val index = abs(name.hashCode()) % colors.size
            return colors[index]
        }
    }
}