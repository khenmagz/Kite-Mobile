package fragments

import android.app.Dialog
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import coil.load
import com.example.kite.R
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class CourseBottomSheetFragment : BottomSheetDialogFragment() {

    private val db = FirebaseFirestore.getInstance()
    private val mainViewModel: MainViewModel by activityViewModels()
    private val auth = FirebaseAuth.getInstance()

    private var isFavorite = false
    private lateinit var ivFavorite: ImageView

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener { dialogInterface ->
            val bottomSheetDialog = dialogInterface as BottomSheetDialog
            val bottomSheet = bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.setBackgroundResource(android.R.color.transparent)
        }
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.layout_bottom_sheet_course, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        dialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val tvTitle = view.findViewById<TextView>(R.id.tvSheetTitle)
        val tvCategory = view.findViewById<TextView>(R.id.tvSheetCategory)
        val tvType = view.findViewById<TextView>(R.id.tvSheetType)
        val tvDescription = view.findViewById<TextView>(R.id.tvSheetDescription)
        val tvDuration = view.findViewById<TextView>(R.id.tvSheetDuration)
        val ivSheetHeaderImage = view.findViewById<ImageView>(R.id.ivSheetHeaderImage)
        ivFavorite = view.findViewById(R.id.ivFavorite)
        val btnStartCourse = view.findViewById<Button>(R.id.btnStartCourse)

        val courseId = arguments?.getString("courseId") ?: return
        val category = arguments?.getString("category") ?: "Uncategorized"
        val courseTitle = arguments?.getString("title") ?: "Course Title"

        arguments?.let {
            tvTitle.text = courseTitle
            tvCategory.text = category

            val rawType = it.getString("type") ?: "Standard"
            tvType.text = rawType.replace("_", " ")

            tvDescription.text = it.getString("description") ?: "No description available."
            tvDuration.text = it.getString("duration") ?: "Unknown duration"

            val imageUrl = it.getString("imageUrl") ?: ""
            if (imageUrl.isNotEmpty()) {
                ivSheetHeaderImage.load(imageUrl) {
                    crossfade(true)
                    placeholder(android.R.color.darker_gray)
                    error(android.R.color.darker_gray)
                }
            }
        }

        checkFavoriteStatus(courseTitle)

        ivFavorite.setOnClickListener {
            toggleFavorite(courseTitle)
        }

        btnStartCourse.setOnClickListener {
            // Prevent double-clicking
            btnStartCourse.isEnabled = false

            mainViewModel.clearCurrentLessons()

            // Fire and forget the database update
            recordUniqueEnrollment(courseId, category)

            // Dismiss the sheet and navigate
            dismiss()

            val curriculumFragment = CurriculumFragment.newInstance(
                category = category,
                career = courseId,
                title = courseTitle
            )

            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, curriculumFragment)
                .addToBackStack(null)
                .commit()
        }
    }

    // ==========================================
    // ANALYTICS: YOUTUBE-STYLE VIEW TRACKING
    // ==========================================
    private fun recordUniqueEnrollment(courseId: String, categoryId: String) {
        val userId = auth.currentUser?.uid
        if (userId == null || courseId.isEmpty() || categoryId == "Uncategorized") return

        val dbCategoryKey = categoryId.lowercase().replace(" ", "_")
        val userRef = db.collection("users").document(userId)

        // 🚀 FIX: Use requireActivity() so the callback survives even after the BottomSheet is dismissed!
        userRef.get().addOnSuccessListener(requireActivity()) { doc ->
            val enrolledCareers = doc.get("enrolled_careers") as? Map<String, Boolean> ?: emptyMap()
            val enrolledCategories = doc.get("enrolled_categories") as? Map<String, Boolean> ?: emptyMap()

            val hasEnrolledCareer = enrolledCareers[courseId] == true
            val hasEnrolledCategory = enrolledCategories[dbCategoryKey] == true

            if (hasEnrolledCareer) {
                Log.d("AnalyticsDebug", "⏭️ User already enrolled in this career. No increment.")
                return@addOnSuccessListener
            }

            val batch = db.batch()
            val categoryRef = db.collection("career_categories").document(dbCategoryKey)
            val careerRef = categoryRef.collection("careers").document(courseId)

            batch.update(careerRef, "enrollmentCount", FieldValue.increment(1))
            batch.set(userRef, hashMapOf("enrolled_careers" to hashMapOf(courseId to true)), SetOptions.merge())

            if (!hasEnrolledCategory) {
                batch.update(categoryRef, "enrollmentCount", FieldValue.increment(1))
                batch.set(userRef, hashMapOf("enrolled_categories" to hashMapOf(dbCategoryKey to true)), SetOptions.merge())
            }

            batch.commit()
                .addOnSuccessListener(requireActivity()) {
                    Log.d("AnalyticsDebug", "✅ SUCCESS: Unique enrollment counts updated!")
                }
                .addOnFailureListener(requireActivity()) { e ->
                    Log.e("AnalyticsDebug", "❌ FIREBASE ERROR: ${e.message}")
                }
        }
    }

    // ==========================================
    // FAVORITE LOGIC
    // ==========================================
    private fun checkFavoriteStatus(careerTitle: String) {
        val userId = auth.currentUser?.uid ?: return

        db.collection("users").document(userId).get()
            .addOnSuccessListener(requireActivity()) { document ->
                if (document.exists()) {
                    val favorites = document.get("favorites") as? List<String> ?: listOf()
                    isFavorite = favorites.contains(careerTitle)
                    updateFavoriteIcon()
                }
            }
    }

    private fun toggleFavorite(careerTitle: String) {
        val userId = auth.currentUser?.uid ?: return
        val userRef = db.collection("users").document(userId)

        if (isFavorite) {
            userRef.update("favorites", FieldValue.arrayRemove(careerTitle))
            isFavorite = false
            Toast.makeText(requireContext(), "Removed from Favorites", Toast.LENGTH_SHORT).show()
        } else {
            userRef.update("favorites", FieldValue.arrayUnion(careerTitle))
            isFavorite = true
            Toast.makeText(requireContext(), "Added to Favorites!", Toast.LENGTH_SHORT).show()
        }
        updateFavoriteIcon()
    }

    private fun updateFavoriteIcon() {
        if (isFavorite) {
            ivFavorite.setImageResource(R.drawable.ic_favorite_filled)
            ivFavorite.setColorFilter(android.graphics.Color.RED)
        } else {
            ivFavorite.setImageResource(R.drawable.ic_favorite_border)
            ivFavorite.setColorFilter(android.graphics.Color.WHITE)
        }
    }

    companion object {
        fun newInstance(courseId: String, title: String, category: String, description: String, duration: String, imageUrl: String, type: String): CourseBottomSheetFragment {
            val fragment = CourseBottomSheetFragment()
            val args = Bundle()
            args.putString("courseId", courseId)
            args.putString("title", title)
            args.putString("category", category)
            args.putString("description", description)
            args.putString("duration", duration)
            args.putString("imageUrl", imageUrl)
            args.putString("type", type)
            fragment.arguments = args
            return fragment
        }
    }
}