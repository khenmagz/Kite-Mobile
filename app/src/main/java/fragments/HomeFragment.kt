package fragments

import android.animation.ObjectAnimator
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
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
import com.bumptech.glide.Glide
import com.example.kite.AssessmentFragment
import com.example.kite.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView
import kotlin.math.abs

class HomeFragment : Fragment() {

    private lateinit var tvGreeting: TextView
    private lateinit var btnAssessment: Button
    private lateinit var homeAvatarContainer: FrameLayout
    private lateinit var homeAvatarLetterTv: TextView
    private lateinit var homeIvProfilePic: ShapeableImageView
    private lateinit var layoutEmptyState: LinearLayout
    private lateinit var layoutResultState: LinearLayout
    private lateinit var tvHomeTitle: TextView
    private lateinit var tvHomeTagline: TextView
    private lateinit var tvHomeDescription: TextView
    private lateinit var tvHomeMatchPercentage: TextView
    private lateinit var homeProgress: ProgressBar
    private lateinit var btnExplorePath: MaterialButton
    private lateinit var btnRetakeAssessment: MaterialButton

    private val mainViewModel: MainViewModel by activityViewModels()
    // 🔥 Added CourseViewModel to handle the background preloading
    private val courseViewModel: CourseViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)

        tvGreeting = view.findViewById(R.id.tvGreeting)
        homeAvatarContainer = view.findViewById(R.id.homeAvatarContainer)
        homeAvatarLetterTv = view.findViewById(R.id.homeAvatarLetterTv)
        homeIvProfilePic = view.findViewById(R.id.homeIvProfilePic) // 🔥 Initialized Profile Pic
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

        btnAssessment.setOnClickListener { openAssessmentFragment() }
        btnRetakeAssessment.setOnClickListener { showRetakeDialog() }

        mainViewModel.startUserListener()

        mainViewModel.userData.observe(viewLifecycleOwner) { data ->
            applyUserDataToUI(data)
        }

        // 🔥 1. Tell MainViewModel to fetch the courses right away
        mainViewModel.loadCoursesIfNeeded()

        // 🔥 2. Setup the Head-Start Preloader!
        mainViewModel.coursesLiveData.observe(viewLifecycleOwner, object : Observer<List<Career>> {
            override fun onChanged(courses: List<Career>) {
                if (courses.isNotEmpty()) {
                    // Start downloading all lessons silently in the background
                    courseViewModel.turboPreloadAllCourses(courses)
                    // Remove this observer so it only triggers the preload once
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
        val photoUrl = data["photoUrl"] as? String // 🔥 Grabbed photoUrl from data

        tvGreeting.text = "Hello, $finalName"
        setupAvatar(finalName, photoUrl) // 🔥 Passed photoUrl to logic

        val topCareer = data["topCareer"] as? String ?: ""
        val resultsMap = data["assessmentResults"] as? Map<String, Number>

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
        // This makes the background transparent so your nice rounded card corners show up!
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))

        // Cancel Button: Just dismiss the dialog
        dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancelRetake).setOnClickListener {
            dialog.dismiss()
        }

        // Start Over Button: Dismiss dialog and launch Assessment
        dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnConfirmRetake).setOnClickListener {
            dialog.dismiss()

            parentFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, AssessmentFragment())
                .commit()
        }

        dialog.show()
    }

    private fun loadCategoryDetails(category: String, percent: Int) {
        layoutEmptyState.visibility = View.GONE
        layoutResultState.visibility = View.VISIBLE

        mainViewModel.getCategoryData(category) { data ->
            if (!isAdded || data == null) return@getCategoryData
            applyCategoryDataToUI(data, percent, category)
        }
    }

    private fun applyCategoryDataToUI(data: Map<String, Any>, percent: Int, fallbackCategory: String) {
        tvHomeTitle.text = data["title"] as? String ?: fallbackCategory
        tvHomeTagline.text = data["tagline"] as? String ?: ""
        tvHomeDescription.text = data["description"] as? String ?: ""
        tvHomeMatchPercentage.text = "$percent%"

        ObjectAnimator.ofInt(homeProgress, "progress", 0, percent).apply {
            duration = 1000
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    private fun showEmptyState() {
        layoutResultState.visibility = View.GONE
        layoutEmptyState.visibility = View.VISIBLE
    }

    // 🔥 Renamed and updated to handle both Initials and Glide Image
    private fun setupAvatar(name: String, photoUrl: String?) {
        if (!photoUrl.isNullOrEmpty()) {
            homeIvProfilePic.visibility = View.VISIBLE
            homeAvatarLetterTv.visibility = View.GONE
            Glide.with(this).load(photoUrl).into(homeIvProfilePic)
        } else {
            homeIvProfilePic.visibility = View.GONE
            homeAvatarLetterTv.visibility = View.VISIBLE
            val colorHex = AppCache.getAvatarColorHex(name)
            homeAvatarLetterTv.text = name.firstOrNull()?.uppercase() ?: "U"
            homeAvatarContainer.backgroundTintList =
                ColorStateList.valueOf(Color.parseColor(colorHex))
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