package fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import coil.load // 🔥 Imported Coil
import com.example.kite.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class CourseBottomSheetFragment : BottomSheetDialogFragment() {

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
        val tvDescription = view.findViewById<TextView>(R.id.tvSheetDescription)
        val tvDuration = view.findViewById<TextView>(R.id.tvSheetDuration)
        val ivSheetHeaderImage = view.findViewById<ImageView>(R.id.ivSheetHeaderImage) // 🔥 Added this

        val btnStartCourse = view.findViewById<Button>(R.id.btnStartCourse)

        arguments?.let {
            tvTitle.text = it.getString("title") ?: "Course Title"
            tvCategory.text = it.getString("category") ?: "Category"
            tvDescription.text = it.getString("description") ?: "No description available."
            tvDuration.text = it.getString("duration") ?: "Unknown duration"

            // 🔥 Load the image!
            val imageUrl = it.getString("imageUrl") ?: ""
            if (imageUrl.isNotEmpty()) {
                ivSheetHeaderImage.load(imageUrl) {
                    crossfade(true)
                    placeholder(android.R.color.darker_gray)
                    error(android.R.color.darker_gray)
                }
            }
        }

        btnStartCourse.setOnClickListener {
            dismiss()

            val passedCategory = arguments?.getString("category") ?: "technology"
            val passedTitle = arguments?.getString("title") ?: "Course Title"
            val passedCareer = passedTitle

            val curriculumFragment = CurriculumFragment.newInstance(
                category = passedCategory,
                career = passedCareer,
                title = passedTitle
            )

            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, curriculumFragment)
                .addToBackStack(null)
                .commit()
        }
    }

    companion object {
        // 🔥 Added imageUrl to the parameters
        fun newInstance(title: String, category: String, description: String, duration: String, imageUrl: String): CourseBottomSheetFragment {
            val fragment = CourseBottomSheetFragment()
            val args = Bundle()
            args.putString("title", title)
            args.putString("category", category)
            args.putString("description", description)
            args.putString("duration", duration)
            args.putString("imageUrl", imageUrl) // Passed it here
            fragment.arguments = args
            return fragment
        }
    }
}