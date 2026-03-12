package com.example.kite

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.math.sin

class FristSetupFragment : Fragment() {

    private lateinit var floatingCard: View
    private lateinit var kite: View
    private lateinit var subtitle: View
    private lateinit var questionsContainer: View
    private lateinit var spinnerEducation: Spinner
    private lateinit var nicknameEt: EditText
    private lateinit var submitBtn: Button

    private var kiteFloatAnimator: ValueAnimator? = null

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_frist_setup, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        floatingCard = view.findViewById(R.id.floatingCard)
        kite = view.findViewById(R.id.kiteImage)
        subtitle = view.findViewById(R.id.subtitle)
        questionsContainer = view.findViewById(R.id.questionsContainer)
        spinnerEducation = view.findViewById(R.id.spinnerEducation)
        nicknameEt = view.findViewById(R.id.editTextName)
        submitBtn = view.findViewById(R.id.btnSubmit)

        // Initialize Spinner
        val educationList = listOf("High School", "Vocational / TESDA", "College", "Graduate Studies")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, educationList)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerEducation.adapter = adapter

        // Set Spinner background to white
        spinnerEducation.setBackgroundColor(resources.getColor(android.R.color.white, null))

        playEntranceAnimation()

        // 🔹 Submit button click listener
        submitBtn.setOnClickListener {
            val nickname = nicknameEt.text.toString().trim()
            val education = spinnerEducation.selectedItem.toString()

            if (nickname.isEmpty()) {
                Toast.makeText(requireContext(), "Please enter a nickname", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val uid = auth.currentUser?.uid
            if (uid == null) {
                Toast.makeText(requireContext(), "User not logged in", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val userData = hashMapOf(
                "displayName" to nickname,
                "education" to education,
                "isProfileCompleted" to true
            )

            firestore.collection("users").document(uid)
                .update(userData as Map<String, Any>) // Update existing document
                .addOnSuccessListener {
                    Toast.makeText(requireContext(), "Setup completed!", Toast.LENGTH_SHORT).show()
                    // Go to HomeActivity
                    val intent = android.content.Intent(requireContext(), HomeActivity::class.java)
                    intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                .addOnFailureListener { e ->
                    // If update fails (maybe document doesn't exist), create it
                    firestore.collection("users").document(uid)
                        .set(userData)
                        .addOnSuccessListener {
                            Toast.makeText(requireContext(), "Setup completed!", Toast.LENGTH_SHORT).show()
                            // Go to HomeActivity
                            val intent = android.content.Intent(requireContext(), HomeActivity::class.java)
                            intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                        }
                        .addOnFailureListener { ex ->
                            Toast.makeText(requireContext(), "Error: ${ex.message}", Toast.LENGTH_SHORT).show()
                        }
                }
        }
    }

    private fun playEntranceAnimation() {

        // 1️⃣ Card slides up
        floatingCard.animate()
            .translationY(0f)
            .setDuration(600)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {

                // 2️⃣ Kite flies up + straightens
                kite.animate()
                    .translationY(0f)
                    .rotation(0f)
                    .setDuration(600)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction {
                        // Start floating kite loop
                        startKiteFloat(kite)

                        // 3️⃣ Subtitle fades in
                        subtitle.animate()
                            .alpha(1f)
                            .setDuration(400)
                            .withEndAction {

                                // 4️⃣ Questions + button appear
                                questionsContainer.animate()
                                    .alpha(1f)
                                    .setDuration(400)
                                    .start()
                            }
                            .start()
                    }
                    .start()
            }
            .start()
    }

    private fun startKiteFloat(view: View) {
        val animator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat())
        animator.duration = 3500
        animator.repeatCount = ValueAnimator.INFINITE
        animator.repeatMode = ValueAnimator.RESTART
        animator.interpolator = LinearInterpolator()

        val amplitudeY = 20f
        val amplitudeX = 10f

        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Float
            val offsetY = -sin(value.toDouble()).toFloat() * amplitudeY
            val offsetX = sin((value / 2).toDouble()).toFloat() * amplitudeX

            view.translationY = offsetY
            view.translationX = offsetX
        }

        kiteFloatAnimator = animator
        animator.start()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        kiteFloatAnimator?.cancel() // Stop floating when fragment is destroyed
    }
}
