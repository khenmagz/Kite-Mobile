package fragments

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.kite.CareerAdapter
import com.example.kite.R
import com.google.android.material.imageview.ShapeableImageView
import kotlin.math.abs

class CoursesFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private var allCareersList = mutableListOf<Career>()
    private var displayedCareerList = mutableListOf<Career>()
    private lateinit var adapter: CareerAdapter
    private lateinit var coursesIvProfilePic: ShapeableImageView

    private lateinit var avatarContainer: FrameLayout
    private lateinit var avatarLetterTv: TextView
    private lateinit var tvGreetingCourses: TextView
    private lateinit var etSearchCourses: EditText
    private lateinit var ivFilterCourses: ImageView
    private var currentCategoryFilter: String = "All"

    private val mainViewModel: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ) = inflater.inflate(R.layout.fragment_courses, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        avatarContainer = view.findViewById(R.id.coursesAvatarContainer)
        avatarLetterTv = view.findViewById(R.id.coursesAvatarLetterTv)
        tvGreetingCourses = view.findViewById(R.id.tvGreetingCourses)
        etSearchCourses = view.findViewById(R.id.etSearchCourses)
        ivFilterCourses = view.findViewById(R.id.ivFilterCourses)
        recyclerView = view.findViewById(R.id.rvCourses)
        coursesIvProfilePic = view.findViewById(R.id.coursesIvProfilePic)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.setHasFixedSize(true)

        adapter = CareerAdapter(displayedCareerList) { selectedCareer ->
            // 🔥 Passing the imageUrl to the Bottom Sheet!
            val bottomSheet = CourseBottomSheetFragment.newInstance(
                title = selectedCareer.title ?: "Unknown",
                category = selectedCareer.category ?: "Unknown",
                description = selectedCareer.description ?: "No description available.",
                duration = selectedCareer.duration ?: "Unknown",
                imageUrl = selectedCareer.imageUrl ?: "" // Added this line
            )
            bottomSheet.show(childFragmentManager, "CourseBottomSheet")
        }
        recyclerView.adapter = adapter

        setupSearchAndFilter()

        tvGreetingCourses.text = "Loading..."
        avatarLetterTv.text = ""

        mainViewModel.startUserListener()

        mainViewModel.userData.observe(viewLifecycleOwner) { data ->
            val displayName = data["displayName"] as? String ?: "User"
            val firstName = displayName.split(" ").firstOrNull() ?: "User"
            val photoUrl = data["photoUrl"] as? String

            tvGreetingCourses.text = "Hello, $firstName"

            if (!photoUrl.isNullOrEmpty()) {
                coursesIvProfilePic.visibility = View.VISIBLE
                avatarLetterTv.visibility = View.GONE
                Glide.with(this).load(photoUrl).into(coursesIvProfilePic)
            } else {
                coursesIvProfilePic.visibility = View.GONE
                avatarLetterTv.visibility = View.VISIBLE
                val colorHex = AppCache.getAvatarColorHex(firstName)
                avatarLetterTv.text = firstName.firstOrNull()?.uppercase() ?: "U"
                avatarContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorHex))
            }
            val colorHex = AppCache.getAvatarColorHex(firstName)
            avatarLetterTv.text = firstName.firstOrNull()?.uppercase() ?: "U"
            avatarContainer.backgroundTintList =
                android.content.res.ColorStateList.valueOf(Color.parseColor(colorHex))
        }

        mainViewModel.coursesLiveData.observe(viewLifecycleOwner) { courses ->
            allCareersList.clear()
            allCareersList.addAll(courses)
            applyFilters()
        }

        mainViewModel.loadCoursesIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.reloadCourses()
    }

    private fun setupSearchAndFilter() {

        etSearchCourses.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilters()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        ivFilterCourses.setOnClickListener {
            showFilterBottomSheet()
        }
    }

    private fun showFilterBottomSheet() {
        val bottomSheet = layoutInflater.inflate(R.layout.layout_bottom_sheet_filter, null)
        val rgCategories = bottomSheet.findViewById<RadioGroup>(R.id.rgCategories)
        val btnApply = bottomSheet.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnApplyFilter)

        when (currentCategoryFilter.lowercase()) {
            "business" -> rgCategories.check(R.id.rbBusiness)
            "communication" -> rgCategories.check(R.id.rbCommunication)
            "engineering" -> rgCategories.check(R.id.rbEngineering)
            "healthcare" -> rgCategories.check(R.id.rbHealthcare)
            "technology" -> rgCategories.check(R.id.rbTechnology)
            else -> rgCategories.check(R.id.rbAll)
        }

        val sheetDialog = com.google.android.material.bottomsheet.BottomSheetDialog(requireContext())
        sheetDialog.setContentView(bottomSheet)
        sheetDialog.show()

        btnApply.setOnClickListener {
            currentCategoryFilter = when (rgCategories.checkedRadioButtonId) {
                R.id.rbBusiness -> "Business"
                R.id.rbCommunication -> "Communication"
                R.id.rbEngineering -> "Engineering"
                R.id.rbHealthcare -> "Healthcare"
                R.id.rbTechnology -> "Technology"
                else -> "All"
            }
            applyFilters()
            sheetDialog.dismiss()
        }
    }

    private fun applyFilters() {
        val searchQuery = etSearchCourses.text.toString().lowercase().trim()
        displayedCareerList.clear()

        for (career in allCareersList) {
            val matchesSearch =
                searchQuery.isEmpty() ||
                        career.title?.lowercase()?.contains(searchQuery) == true ||
                        career.category?.lowercase()?.contains(searchQuery) == true

            val matchesCategory =
                currentCategoryFilter == "All" ||
                        career.category?.equals(currentCategoryFilter, ignoreCase = true) == true

            if (matchesSearch && matchesCategory) {
                displayedCareerList.add(career)
            }
        }

        adapter.notifyDataSetChanged()
    }

    fun loadCourses(onComplete: (() -> Unit)? = null) {
        mainViewModel.reloadCourses()
        onComplete?.invoke()
    }

    object AppCache {
        fun getAvatarColorHex(name: String): String {
            val colors = listOf(
                "#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5",
                "#2196F3", "#00BCD4", "#009688", "#4CAF50", "#FF9800", "#FF5722"
            )
            val index = abs(name.hashCode()) % colors.size
            return colors[index]
        }
    }
}