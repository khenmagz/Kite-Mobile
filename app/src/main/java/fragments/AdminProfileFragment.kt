package fragments

import activities.MainActivity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.kite.databinding.FragmentAdminProfileBinding
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AdminProfileFragment : Fragment() {

    private var _binding: FragmentAdminProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        loadAdminData()

        binding.btnUpdatePassword.setOnClickListener {
            changePassword()
        }

        binding.btnLogout.setOnClickListener {
            logoutAdmin()
        }
    }

    private fun loadAdminData() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            val uid = currentUser.uid

            // Show email from Auth immediately
            binding.tvAdminEmail.text = currentUser.email

            // Fetch extra details from Firestore (displayName, role)
            firestore.collection("users").document(uid).get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        val name = document.getString("displayName") ?: "Admin User"
                        val role = document.getString("role")?.uppercase() ?: "ADMIN"

                        binding.tvAdminName.text = name
                        binding.chipRole.text = role
                    }
                }
                .addOnFailureListener {
                    Toast.makeText(requireContext(), "Failed to load profile data.", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun changePassword() {
        val currentPassword = binding.etCurrentPassword.text.toString().trim()
        val newPassword = binding.etNewPassword.text.toString().trim()
        val confirmPassword = binding.etConfirmPassword.text.toString().trim()

        // 1. Basic Validation
        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(requireContext(), "Please fill in all fields", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword.length < 6) {
            binding.tilNewPassword.error = "Password must be at least 6 characters"
            return
        } else {
            binding.tilNewPassword.error = null
        }

        if (newPassword != confirmPassword) {
            binding.tilConfirmPassword.error = "Passwords do not match"
            return
        } else {
            binding.tilConfirmPassword.error = null
        }

        val user = auth.currentUser
        val email = user?.email

        if (user != null && email != null) {
            binding.progressBar.visibility = View.VISIBLE
            binding.btnUpdatePassword.isEnabled = false

            // 2. Re-authenticate User
            val credential = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(credential)
                .addOnSuccessListener {
                    // 3. Re-auth successful, update to new password
                    user.updatePassword(newPassword)
                        .addOnSuccessListener {
                            binding.progressBar.visibility = View.GONE
                            binding.btnUpdatePassword.isEnabled = true

                            // Clear fields
                            binding.etCurrentPassword.text?.clear()
                            binding.etNewPassword.text?.clear()
                            binding.etConfirmPassword.text?.clear()

                            Toast.makeText(requireContext(), "Password updated successfully!", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener { e ->
                            binding.progressBar.visibility = View.GONE
                            binding.btnUpdatePassword.isEnabled = true
                            Toast.makeText(requireContext(), "Failed to update password: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                }
                .addOnFailureListener {
                    binding.progressBar.visibility = View.GONE
                    binding.btnUpdatePassword.isEnabled = true
                    binding.tilCurrentPassword.error = "Incorrect current password"
                }
        }
    }

    private fun logoutAdmin() {
        auth.signOut()
        Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()

        // Navigate back to Login/Splash screen and clear backstack
        val intent = Intent(requireActivity(), MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}