package fragments

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.kite.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import models.UserModel
import kotlin.math.abs

class UserDetailsBottomSheet(private val user: UserModel) : BottomSheetDialogFragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.dialog_user_details, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind text details
        view.findViewById<TextView>(R.id.sheetTvName).text = user.displayName
        view.findViewById<TextView>(R.id.sheetTvEmail).text = user.email
        view.findViewById<TextView>(R.id.sheetTvEducation).text = user.educationLevel
        view.findViewById<TextView>(R.id.sheetTvTopCareer).text = user.topCareer.replaceFirstChar { it.uppercase() }

        // 🔥 NEW: Bind Kite ID
        val tvUserId = view.findViewById<TextView>(R.id.sheetTvUserId)
        tvUserId.text = "Kite ID: #${user.id.take(8).uppercase()}"

        // Setup Avatar
        val avatarContainer = view.findViewById<FrameLayout>(R.id.sheetAvatarContainer)
        val avatarInitial = view.findViewById<TextView>(R.id.sheetAvatarInitial)
        val avatarImage = view.findViewById<ImageView>(R.id.sheetAvatarImage)

        if (user.photoUrl.isNotEmpty()) {
            avatarInitial.visibility = View.GONE
            avatarImage.visibility = View.VISIBLE
            Glide.with(this).load(user.photoUrl).circleCrop().into(avatarImage)
            avatarContainer.backgroundTintList = null
        } else {
            avatarInitial.visibility = View.VISIBLE
            avatarImage.visibility = View.GONE
            val initial = user.displayName.firstOrNull()?.uppercase() ?: "U"
            avatarInitial.text = initial

            val colorHex = getAvatarColorHex(user.displayName)
            avatarContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorHex))
        }

        // Setup Horizontal Aptitude Breakdown
        val tvAptitudeTitle = view.findViewById<TextView>(R.id.tvAptitudeTitle)
        val aptitudeScrollView = view.findViewById<HorizontalScrollView>(R.id.aptitudeScrollView)
        val assessmentContainer = view.findViewById<LinearLayout>(R.id.assessmentScoresContainer)

        if (user.assessmentResults.isEmpty()) {
            tvAptitudeTitle.visibility = View.GONE
            aptitudeScrollView.visibility = View.GONE
        } else {
            tvAptitudeTitle.visibility = View.VISIBLE
            aptitudeScrollView.visibility = View.VISIBLE
            assessmentContainer.removeAllViews()

            val maxScore = user.assessmentResults.values.maxOrNull() ?: -1L
            val inflater = LayoutInflater.from(requireContext())

            for ((category, score) in user.assessmentResults) {
                val rowView = inflater.inflate(R.layout.item_assessment_score, assessmentContainer, false)
                val tvCategory = rowView.findViewById<TextView>(R.id.tvCategoryName)
                val tvScore = rowView.findViewById<TextView>(R.id.tvScore)

                tvCategory.text = category.replaceFirstChar { it.uppercase() }
                tvScore.text = score.toString()

                if (score == maxScore && maxScore > 0) {
                    tvCategory.setTextColor(Color.parseColor("#0F766E"))
                    tvScore.setTextColor(Color.parseColor("#0F766E"))
                    tvScore.textSize = 24f
                } else {
                    tvCategory.setTextColor(Color.parseColor("#94A3B8"))
                    tvScore.setTextColor(Color.parseColor("#334155"))
                    tvScore.textSize = 20f
                }
                assessmentContainer.addView(rowView)
            }
        }

        // Setup Course Progress
        val tvCourseTitle = view.findViewById<TextView>(R.id.tvCourseProgressTitle)
        val rvCourseProgress = view.findViewById<RecyclerView>(R.id.rvCourseProgress)
        if (user.courseProgressData.isEmpty()) {
            tvCourseTitle.visibility = View.GONE
            rvCourseProgress.visibility = View.GONE
        } else {
            tvCourseTitle.visibility = View.VISIBLE
            rvCourseProgress.visibility = View.VISIBLE
            rvCourseProgress.layoutManager = LinearLayoutManager(requireContext())
            rvCourseProgress.adapter = UserProgressAdapter(user.courseProgressData)
        }

        // Setup Career Progress
        val tvCareerTitle = view.findViewById<TextView>(R.id.tvCareerProgressTitle)
        val rvCareerProgress = view.findViewById<RecyclerView>(R.id.rvCareerProgress)
        if (user.careerProgressData.isEmpty()) {
            tvCareerTitle.visibility = View.GONE
            rvCareerProgress.visibility = View.GONE
        } else {
            tvCareerTitle.visibility = View.VISIBLE
            rvCareerProgress.visibility = View.VISIBLE
            rvCareerProgress.layoutManager = LinearLayoutManager(requireContext())
            rvCareerProgress.adapter = UserProgressAdapter(user.careerProgressData)
        }

        // 🔥 NEW: Setup Certificates!
        val tvCertificatesTitle = view.findViewById<TextView>(R.id.tvCertificatesTitle)
        val certificatesContainer = view.findViewById<LinearLayout>(R.id.certificatesContainer)

        // This checks the new certificates list in your UserModel
        if (user.certificates.isEmpty()) {
            tvCertificatesTitle.visibility = View.GONE
            certificatesContainer.visibility = View.GONE
        } else {
            tvCertificatesTitle.visibility = View.VISIBLE
            certificatesContainer.visibility = View.VISIBLE
            certificatesContainer.removeAllViews()

            // Create a nice little UI card for each certificate dynamically
            for (certName in user.certificates) {
                val certText = TextView(requireContext()).apply {
                    text = "🏆 $certName"
                    textSize = 16f
                    setTextColor(Color.parseColor("#15A693"))
                    setPadding(32, 24, 32, 24)
                    background = androidx.core.content.ContextCompat.getDrawable(requireContext(), R.drawable.gradient_bottom_shadow) // You can reuse this or create a bg_card.xml
                    backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E8F6F4"))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 0, 0, 16) }
                }
                certificatesContainer.addView(certText)
            }
        }
    }

    private fun getAvatarColorHex(name: String): String {
        val colors = listOf("#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#00BCD4", "#009688", "#4CAF50")
        return colors[abs(name.hashCode()) % colors.size]
    }
}