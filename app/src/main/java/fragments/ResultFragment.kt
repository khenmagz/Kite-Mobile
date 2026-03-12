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
import com.example.kite.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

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

    private val db = FirebaseFirestore.getInstance()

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

        val primary = arguments?.getString("primary") ?: ""
        val secondary = arguments?.getString("secondary") ?: ""
        val primaryPercent = arguments?.getInt("primaryPercent") ?: 0
        val secondaryPercent = arguments?.getInt("secondaryPercent") ?: 0

        tvTitle.text = "Analyzing Data..."
        tvDescription.text = "Fetching your career match from the database. This may take a moment on slower networks."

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
            parentFragmentManager.beginTransaction().replace(R.id.fragmentContainer, HomeFragment()).commit()
        }

        listenToUserResults()

        return view
    }


    private fun loadCategory(category: String, isPrimary: Boolean, percent: Int) {
        if (category.isEmpty()) return

        val docRef = db.collection("career_categories").document(category)

        // 1. addSnapshotListener fires INSTANTLY with local cache,
        // without waiting for the network to finish uploading your quiz!
        docRef.addSnapshotListener { snapshot, error ->
            if (error != null || !isAdded) return@addSnapshotListener

            if (snapshot != null && snapshot.exists()) {
                applyCategoryData(snapshot, isPrimary, percent)
            } else {
                // 2. Fallback: Try the capitalized version with a listener too
                val capitalizedCategory = category.replaceFirstChar { it.uppercase() }
                val capDocRef = db.collection("career_categories").document(capitalizedCategory)

                capDocRef.addSnapshotListener { capSnapshot, capError ->
                    if (capError != null || !isAdded) return@addSnapshotListener

                    if (capSnapshot != null && capSnapshot.exists()) {
                        applyCategoryData(capSnapshot, isPrimary, percent)
                    } else if (isPrimary) {
                        // Still loading or missing from database
                        tvTitle.text = "Loading Category..."
                        tvDescription.text = "Fetching details for $category."
                    }
                }
            }
        }
    }


    private fun listenToUserResults() {
        val user = FirebaseAuth.getInstance().currentUser ?: return

        db.collection("users").document(user.uid).addSnapshotListener { snapshot, error ->
            if (error != null || !isAdded) return@addSnapshotListener

            if (snapshot != null && snapshot.exists()) {
                // 1. Instantly grab the results from local storage
                val topCareer = snapshot.getString("topCareer") ?: ""
                val secondaryCareer = snapshot.getString("secondaryCareer") ?: ""

                // Get the percentages out of the map
                val resultsMap = snapshot.get("assessmentResults") as? Map<String, Number>
                val primaryPercent = resultsMap?.get(topCareer.lowercase())?.toInt() ?: 0
                val secondaryPercent = resultsMap?.get(secondaryCareer.lowercase())?.toInt() ?: 0

                // 2. INSTANTLY update the UI so the screen is never blank!
                // (Make sure to change these IDs to match your actual TextView IDs in ResultFragment)
                view?.findViewById<TextView>(R.id.tvTitle)?.text = topCareer.replaceFirstChar { it.uppercase() }
                view?.findViewById<TextView>(R.id.tvMatchPercentage)?.text = "$primaryPercent%"

                // 3. Now that the UI looks good, silently load the long descriptions in the background
                if (topCareer.isNotEmpty()) {
                    loadCategory(topCareer, true, primaryPercent)
                }
                if (secondaryCareer.isNotEmpty()) {
                    loadCategory(secondaryCareer, false, secondaryPercent)
                }
            }
        }
    }

    private fun applyCategoryData(doc: DocumentSnapshot, isPrimary: Boolean, percent: Int) {
        val title = doc.getString("title") ?: ""
        val tagline = doc.getString("tagline") ?: ""
        val description = doc.getString("description") ?: ""
        val nextStep = doc.getString("nextStep") ?: ""

        if (isPrimary) {
            tvTitle.text = title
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
            tvSecondaryInterestTitle.text = "You also show interest in ${title.replaceFirstChar { it.uppercase() }}"
            tvSecondaryInterestDesc.text = "($percent% Match). This path might be a great alternative or a way to specialize your skills."
        }
    }
}