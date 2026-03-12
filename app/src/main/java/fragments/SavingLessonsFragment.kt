package fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.kite.R

class SavingLessonsFragment : Fragment() {

    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView

    companion object {
        fun newInstance() = SavingLessonsFragment()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_saving_lessons, container, false)
        progressBar = view.findViewById(R.id.pbSaving)
        tvStatus = view.findViewById(R.id.tvSavingStatus)

        progressBar.isIndeterminate = true
        tvStatus.text = "Saving lessons..."

        return view
    }

    // We deleted stopSaving() because CurriculumFragment handles the navigation now!
}