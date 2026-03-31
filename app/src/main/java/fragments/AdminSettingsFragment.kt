package fragments

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.bumptech.glide.Glide
import com.example.kite.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class AdminSettingsFragment : Fragment() {

    private val viewModel: AdminCourseViewModel by viewModels()

    // UI Elements
    private lateinit var toggleModeGroup: MaterialButtonToggleGroup
    private lateinit var layoutCourseSelector: TextInputLayout
    private lateinit var dropdownCourseSelector: AutoCompleteTextView
    private lateinit var dropdownCategory: AutoCompleteTextView
    private lateinit var layoutCourseId: TextInputLayout
    private lateinit var dropdownType: AutoCompleteTextView
    private lateinit var etCourseId: TextInputEditText
    private lateinit var etCourseTitle: TextInputEditText
    private lateinit var etCourseDesc: TextInputEditText
    private lateinit var etDuration: TextInputEditText
    private lateinit var switchIsActive: MaterialSwitch

    private lateinit var ivCoursePreview: ImageView
    private lateinit var btnPickImage: MaterialButton
    private lateinit var btnAddLesson: MaterialButton
    private lateinit var btnSaveCourse: MaterialButton
    private lateinit var btnDeleteCourse: MaterialButton
    private lateinit var uploadProgressBar: ProgressBar
    private lateinit var lessonsContainer: LinearLayout

    // State Variables
    private var selectedImageUri: Uri? = null
    private var existingImageUrl: String? = null
    private var isEditMode = false
    private var currentCoursesList: List<Map<String, Any>> = emptyList()

    // 🔥 Pagination State Variables
    private var allFetchedLessons: List<AdminLessonInput> = emptyList()
    private var currentDisplayedLessonCount = 0
    private val LESSON_CHUNK_SIZE = 6
    private lateinit var btnLoadMore: MaterialButton

    // Launch gallery to pick image
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            ivCoursePreview.setImageURI(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_admin_settings, container, false)
        initViews(view)
        setupToggleGroup()
        setupDropdowns()
        setupListeners()
        observeViewModel()
        return view
    }

    private fun initViews(view: View) {
        toggleModeGroup = view.findViewById(R.id.toggleModeGroup)
        layoutCourseSelector = view.findViewById(R.id.layoutCourseSelector)
        dropdownCourseSelector = view.findViewById(R.id.dropdownCourseSelector)
        dropdownCategory = view.findViewById(R.id.dropdownCategory)
        layoutCourseId = view.findViewById(R.id.layoutCourseId)
        dropdownType = view.findViewById(R.id.dropdownType)
        etCourseId = view.findViewById(R.id.etCourseId)
        etCourseTitle = view.findViewById(R.id.etCourseTitle)
        etCourseDesc = view.findViewById(R.id.etCourseDesc)
        etDuration = view.findViewById(R.id.etDuration)
        switchIsActive = view.findViewById(R.id.switchIsActive)
        ivCoursePreview = view.findViewById(R.id.ivCoursePreview)
        btnPickImage = view.findViewById(R.id.btnPickImage)
        btnAddLesson = view.findViewById(R.id.btnAddLesson)
        btnSaveCourse = view.findViewById(R.id.btnSaveCourse)
        btnDeleteCourse = view.findViewById(R.id.btnDeleteCourse)
        uploadProgressBar = view.findViewById(R.id.uploadProgressBar)
        lessonsContainer = view.findViewById(R.id.lessonsContainer)

        // Default state
        switchIsActive.visibility = View.GONE

        // 🔥 Create the Load More button programmatically
        btnLoadMore = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Load More Lessons"
            setTextColor(android.graphics.Color.parseColor("#14B8A6"))
            strokeColor = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#14B8A6"))
            setOnClickListener { loadNextLessonChunk() }

            // Add some margins so it looks clean
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 16, 0, 16)
            layoutParams = params
        }
    }

    private fun setupToggleGroup() {
        toggleModeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                isEditMode = (checkedId == R.id.btnModeManage)
                clearForm()

                if (isEditMode) {
                    // Manage Mode
                    layoutCourseSelector.visibility = View.VISIBLE
                    layoutCourseId.isEnabled = false // Don't let them change the Document ID!
                    switchIsActive.visibility = View.VISIBLE
                    btnDeleteCourse.visibility = View.VISIBLE
                    btnSaveCourse.text = "Update Course"

                    // If a category is already selected, fetch its courses
                    val cat = dropdownCategory.text.toString().trim()
                    if (cat.isNotEmpty()) {
                        viewModel.getCoursesByCategory(cat)
                    }
                } else {
                    // Create Mode
                    layoutCourseSelector.visibility = View.GONE
                    layoutCourseId.isEnabled = true
                    switchIsActive.visibility = View.GONE
                    switchIsActive.isChecked = true // Default to active for new courses
                    btnDeleteCourse.visibility = View.GONE
                    btnSaveCourse.text = "Save New Course"
                }
            }
        }
    }

    private fun setupDropdowns() {
        val categories = arrayOf("Technology", "Business", "Communication", "Engineering", "Healthcare")
        val catAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, categories)
        dropdownCategory.setAdapter(catAdapter)

        val types = arrayOf("skill_based", "corporate", "licensure")
        val typeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, types)
        dropdownType.setAdapter(typeAdapter)

        // When a category is picked in Edit mode, fetch the courses
        dropdownCategory.setOnItemClickListener { _, _, _, _ ->
            if (isEditMode) {
                val selectedCat = dropdownCategory.text.toString().trim()
                dropdownCourseSelector.text.clear()
                clearFormButKeepCategory()
                viewModel.getCoursesByCategory(selectedCat)
            }
        }

        // When a specific course is picked, populate the form
        dropdownCourseSelector.setOnItemClickListener { _, _, position, _ ->
            val selectedCourse = currentCoursesList[position]
            populateCourseForm(selectedCourse)
        }
    }

    private fun setupListeners() {
        btnPickImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        btnAddLesson.setOnClickListener {
            addLessonBlock(null) // null means it's a blank new lesson
        }

        btnSaveCourse.setOnClickListener {
            validateAndSave()
        }

        btnDeleteCourse.setOnClickListener {
            showDeleteConfirmationDialog()
        }
    }

    // 🔥 Dynamic Lesson UI (Handles both blank and pre-filled lessons)
    private fun addLessonBlock(prefilledData: AdminLessonInput?) {
        val lessonView = layoutInflater.inflate(R.layout.item_admin_lesson, lessonsContainer, false)

        val tvHeader = lessonView.findViewById<TextView>(R.id.tvLessonHeader)
        val etTitle = lessonView.findViewById<EditText>(R.id.etLessonTitle)
        val etContent = lessonView.findViewById<EditText>(R.id.etLessonContent)
        val btnAddExample = lessonView.findViewById<Button>(R.id.btnAddExample)
        val examplesContainer = lessonView.findViewById<LinearLayout>(R.id.examplesContainer)

        // Calculate actual lesson number (excluding the load more button if it's there)
        var actualLessonCount = 0
        for (i in 0 until lessonsContainer.childCount) {
            if (lessonsContainer.getChildAt(i).findViewById<TextView>(R.id.tvLessonHeader) != null) {
                actualLessonCount++
            }
        }
        tvHeader.text = "Lesson ${actualLessonCount + 1}"

        // If we are editing and have data, fill it in!
        if (prefilledData != null) {
            etTitle.setText(prefilledData.title)
            etContent.setText(prefilledData.content)

            for (exampleText in prefilledData.examples) {
                val exampleView = layoutInflater.inflate(R.layout.item_admin_example, examplesContainer, false)
                exampleView.findViewById<EditText>(R.id.etExampleItem).setText(exampleText)
                examplesContainer.addView(exampleView)
            }
        }

        btnAddExample.setOnClickListener {
            val exampleView = layoutInflater.inflate(R.layout.item_admin_example, examplesContainer, false)
            examplesContainer.addView(exampleView)
        }

        // If btnLoadMore is currently in the container, we need to add the new lesson ABOVE it
        if (btnLoadMore.parent == lessonsContainer) {
            lessonsContainer.addView(lessonView, lessonsContainer.childCount - 1)
        } else {
            lessonsContainer.addView(lessonView)
        }
    }

    // 🔥 Pagination Logic
    private fun loadNextLessonChunk() {
        // Remove the button briefly so new lessons append cleanly
        lessonsContainer.removeView(btnLoadMore)

        // Calculate how many we should show (cap it at the max array size)
        val endIndex = minOf(currentDisplayedLessonCount + LESSON_CHUNK_SIZE, allFetchedLessons.size)

        for (i in currentDisplayedLessonCount until endIndex) {
            addLessonBlock(allFetchedLessons[i])
        }

        currentDisplayedLessonCount = endIndex

        // If there are still more lessons hidden, put the Load More button back at the bottom
        if (currentDisplayedLessonCount < allFetchedLessons.size) {
            lessonsContainer.addView(btnLoadMore)
        }
    }

    private fun populateCourseForm(course: Map<String, Any>) {
        val courseId = course["id"] as? String ?: ""
        val category = dropdownCategory.text.toString().trim()

        etCourseId.setText(courseId)
        etCourseTitle.setText(course["title"] as? String ?: "")
        etCourseDesc.setText(course["description"] as? String ?: "")
        etDuration.setText(course["duration"] as? String ?: "")

        // Handle dropdowns programmatically without triggering listeners
        dropdownType.setText(course["type"] as? String ?: "", false)

        // Handle isActive toggle
        val isActive = course["isActive"] as? Boolean ?: true
        switchIsActive.isChecked = isActive

        // Handle Image
        existingImageUrl = course["imageUrl"] as? String
        selectedImageUri = null // Reset selected image since we are using existing
        if (!existingImageUrl.isNullOrEmpty()) {
            Glide.with(this).load(existingImageUrl).into(ivCoursePreview)
        } else {
            ivCoursePreview.setImageResource(0)
        }

        // Fetch lessons for this course
        lessonsContainer.removeAllViews() // Clear old lessons
        allFetchedLessons = emptyList()
        currentDisplayedLessonCount = 0
        viewModel.getLessonsForCourse(category, courseId)
    }

    private fun validateAndSave() {
        val category = dropdownCategory.text.toString().trim()
        val type = dropdownType.text.toString().trim()
        val courseId = etCourseId.text.toString().trim().lowercase().replace("\\s+".toRegex(), "_")
        val title = etCourseTitle.text.toString().trim()
        val desc = etCourseDesc.text.toString().trim()
        val duration = etDuration.text.toString().trim()
        val isActive = if (isEditMode) switchIsActive.isChecked else true

        // Validation
        if (category.isEmpty() || type.isEmpty() || courseId.isEmpty() || title.isEmpty()) {
            Toast.makeText(requireContext(), "Please fill all basic fields.", Toast.LENGTH_SHORT).show()
            return
        }

        // In Create mode, an image is required. In Edit mode, it's optional if they keep the old one.
        if (!isEditMode && selectedImageUri == null) {
            Toast.makeText(requireContext(), "Please select a course image.", Toast.LENGTH_SHORT).show()
            return
        }

        val parsedLessons = mutableListOf<AdminLessonInput>()

        // 1. Grab data from the lessons actually visible on the screen
        for (i in 0 until lessonsContainer.childCount) {
            val lessonView = lessonsContainer.getChildAt(i)
            val etTitle = lessonView.findViewById<EditText>(R.id.etLessonTitle)

            // 🔥 Safely skip non-lesson views (like our Load More Button)
            if (etTitle == null) continue

            val etContent = lessonView.findViewById<EditText>(R.id.etLessonContent)
            val examplesContainer = lessonView.findViewById<LinearLayout>(R.id.examplesContainer)

            val examplesList = mutableListOf<String>()
            for (j in 0 until examplesContainer.childCount) {
                val exampleLayout = examplesContainer.getChildAt(j)
                val etExample = exampleLayout.findViewById<EditText>(R.id.etExampleItem)
                val exText = etExample.text.toString().trim()
                if (exText.isNotEmpty()) examplesList.add(exText)
            }

            parsedLessons.add(
                AdminLessonInput(
                    title = etTitle.text.toString().trim(),
                    content = etContent.text.toString().trim(),
                    examples = examplesList,
                    order = parsedLessons.size + 1
                )
            )
        }

        // 🔥 2. Safely append all the hidden lessons the user didn't scroll down to load!
        for (i in currentDisplayedLessonCount until allFetchedLessons.size) {
            val unrenderedLesson = allFetchedLessons[i]
            parsedLessons.add(
                AdminLessonInput(
                    title = unrenderedLesson.title,
                    content = unrenderedLesson.content,
                    examples = unrenderedLesson.examples,
                    order = parsedLessons.size + 1
                )
            )
        }

        viewModel.saveOrUpdateCoursePipeline(
            requireContext().applicationContext,
            selectedImageUri,
            existingImageUrl,
            category,
            courseId,
            title,
            desc,
            duration,
            type,
            isActive,
            parsedLessons,
            isUpdate = isEditMode
        )
    }

    private fun showDeleteConfirmationDialog() {
        val courseId = etCourseId.text.toString().trim()
        val category = dropdownCategory.text.toString().trim()

        if (courseId.isEmpty() || category.isEmpty()) return

        AlertDialog.Builder(requireContext())
            .setTitle("Delete Course")
            .setMessage("Are you sure you want to completely delete '$courseId' and all its lessons? This cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteCourse(category, courseId)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun observeViewModel() {
        // Observe Courses fetched for the dropdown
        viewModel.fetchedCourses.observe(viewLifecycleOwner) { courses ->
            currentCoursesList = courses
            val titles = courses.map { it["title"] as? String ?: "Unknown" }.toTypedArray()
            val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, titles)
            dropdownCourseSelector.setAdapter(adapter)
        }

        // Observe Lessons fetched to populate the UI
        viewModel.fetchedLessons.observe(viewLifecycleOwner) { lessons ->
            lessonsContainer.removeAllViews()

            // 🔥 Save them to memory instead of inflating all at once
            allFetchedLessons = lessons
            currentDisplayedLessonCount = 0

            // Render the first chunk!
            if (lessons.isNotEmpty()) {
                loadNextLessonChunk()
            }
        }

        viewModel.uploadState.observe(viewLifecycleOwner) { state ->
            when (state) {
                1 -> { // Loading
                    btnSaveCourse.isEnabled = false
                    btnDeleteCourse.isEnabled = false
                    uploadProgressBar.visibility = View.VISIBLE
                }
                2 -> { // Success (Save/Update)
                    val msg = if (isEditMode) "Course Updated!" else "Course Created!"
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    btnSaveCourse.isEnabled = true
                    btnDeleteCourse.isEnabled = true
                    uploadProgressBar.visibility = View.GONE
                    clearForm()
                    viewModel.resetState()
                }
                3 -> { // Error
                    btnSaveCourse.isEnabled = true
                    btnDeleteCourse.isEnabled = true
                    uploadProgressBar.visibility = View.GONE
                }
                4 -> { // Deleted Successfully
                    Toast.makeText(requireContext(), "Course Deleted!", Toast.LENGTH_LONG).show()
                    btnSaveCourse.isEnabled = true
                    btnDeleteCourse.isEnabled = true
                    uploadProgressBar.visibility = View.GONE
                    clearForm()

                    // Refresh the course dropdown list
                    val cat = dropdownCategory.text.toString().trim()
                    if (cat.isNotEmpty()) viewModel.getCoursesByCategory(cat)

                    viewModel.resetState()
                }
            }
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { msg ->
            if (msg.isNotEmpty()) {
                Toast.makeText(requireContext(), "Error: $msg", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun clearForm() {
        dropdownCategory.text.clear()
        clearFormButKeepCategory()
    }

    private fun clearFormButKeepCategory() {
        dropdownCourseSelector.text.clear()
        etCourseId.text?.clear()
        etCourseTitle.text?.clear()
        etCourseDesc.text?.clear()
        etDuration.text?.clear()
        dropdownType.text.clear()
        ivCoursePreview.setImageResource(0)
        selectedImageUri = null
        existingImageUrl = null
        lessonsContainer.removeAllViews()
        switchIsActive.isChecked = true

        // 🔥 Reset pagination states
        allFetchedLessons = emptyList()
        currentDisplayedLessonCount = 0
    }
}