package fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.RadioGroup
import com.example.kite.R
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class FilterBottomSheetFragment(
    private val currentSelection: String,
    private val onFilterApplied: (String) -> Unit
) : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.layout_bottom_sheet_filter, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Make background transparent to show our custom rounded corners
        dialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val rgCategories = view.findViewById<RadioGroup>(R.id.rgCategories)
        val btnApply = view.findViewById<Button>(R.id.btnApplyFilter)

        // Pre-select the current filter
        when (currentSelection.lowercase()) {
            "business" -> rgCategories.check(R.id.rbBusiness)
            "communication" -> rgCategories.check(R.id.rbCommunication)
            "engineering" -> rgCategories.check(R.id.rbEngineering)
            "healthcare" -> rgCategories.check(R.id.rbHealthcare)
            "technology" -> rgCategories.check(R.id.rbTechnology)
            else -> rgCategories.check(R.id.rbAll)
        }

        btnApply.setOnClickListener {
            val selectedCategory = when (rgCategories.checkedRadioButtonId) {
                R.id.rbBusiness -> "Business"
                R.id.rbCommunication -> "Communication"
                R.id.rbEngineering -> "Engineering"
                R.id.rbHealthcare -> "Healthcare"
                R.id.rbTechnology -> "Technology"
                else -> "All"
            }

            onFilterApplied(selectedCategory)
            dismiss()
        }
    }
}