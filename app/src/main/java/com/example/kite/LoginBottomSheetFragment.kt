package com.example.kite

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log // 🔥 Added for error logging
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class LoginBottomSheetFragment : BottomSheetDialogFragment() {

    var onSheetShown: (() -> Unit)? = null
    var onSheetHidden: (() -> Unit)? = null
    var onLoginSuccess: ((uid: String) -> Unit)? = null

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var googleSignInClient: GoogleSignInClient

    private lateinit var loginBtn: Button
    private lateinit var googleBtn: LinearLayout

    override fun getTheme(): Int = R.style.TransparentBottomSheetDialog

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener {
            dialog.findViewById<View>(
                com.google.android.material.R.id.design_bottom_sheet
            )?.setBackgroundColor(Color.TRANSPARENT)
            onSheetShown?.invoke()
            dialog.window?.setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            )
        }
        return dialog
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.addBottomSheetCallback(
            object : com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback() {
                override fun onStateChanged(bottomSheet: View, newState: Int) {
                    if (newState == com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN) {
                        onSheetHidden?.invoke()
                        dismiss()
                    }
                }
                override fun onSlide(bottomSheet: View, slideOffset: Float) {}
            }
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_login_bottom_sheet, container, false)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(requireContext(), gso)

        val emailEt = view.findViewById<EditText>(R.id.logEmail)
        val passwordEt = view.findViewById<EditText>(R.id.logPassword)
        loginBtn = view.findViewById(R.id.btnLogin)
        googleBtn = view.findViewById(R.id.btnGoogleLog)
        val togglePasswordIv = view.findViewById<ImageView>(R.id.ivTogglePassword)

        var isPasswordVisible = false
        togglePasswordIv.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                passwordEt.inputType = android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                togglePasswordIv.setImageResource(R.drawable.visibility)
            } else {
                passwordEt.inputType =
                    android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                togglePasswordIv.setImageResource(R.drawable.visibility_off)
            }
            passwordEt.setSelection(passwordEt.text.length)
        }

        // 🔹 Email/password login
        loginBtn.setOnClickListener {
            val email = emailEt.text.toString().trim()
            val password = passwordEt.text.toString().trim()
            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setLoadingState(true) // 🔥 Prevent spam clicking

            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val uid = result.user!!.uid

                    if (!isAdded) return@addOnSuccessListener // 🔥 Crash prevention

                    emailEt.text.clear()
                    passwordEt.text.clear()
                    isPasswordVisible = false
                    togglePasswordIv.setImageResource(R.drawable.visibility_off)

                    // ✅ Check if profile is completed
                    firestore.collection("users").document(uid).get()
                        .addOnSuccessListener { doc ->
                            if (!isAdded) return@addOnSuccessListener

                            val isProfileCompleted = doc.getBoolean("isProfileCompleted") ?: false

                            if (isProfileCompleted) {
                                Toast.makeText(requireContext(), "Login successful", Toast.LENGTH_SHORT).show()
                                val intent = Intent(requireContext(), HomeActivity::class.java)
                                intent.putExtra("uid", uid)
                                startActivity(intent)
                            } else {
                                val intent = Intent(requireContext(), UserSetupActivity::class.java)
                                intent.putExtra("uid", uid)
                                startActivity(intent)
                            }
                            dismiss()
                        }
                        .addOnFailureListener {
                            if (isAdded) setLoadingState(false)
                        }
                }
                .addOnFailureListener { e ->
                    if (!isAdded) return@addOnFailureListener
                    setLoadingState(false)
                    when (e) {
                        is FirebaseAuthInvalidUserException -> Toast.makeText(requireContext(), "No account with this email", Toast.LENGTH_SHORT).show()
                        is FirebaseAuthInvalidCredentialsException -> Toast.makeText(requireContext(), "Invalid password", Toast.LENGTH_SHORT).show()
                        else -> Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                    }
                }
        }

        // 🔹 Google Sign-In
        googleBtn.setOnClickListener {
            setLoadingState(true) // 🔥 Prevent spam clicking
            googleSignInClient.signOut().addOnCompleteListener {
                googleLauncher.launch(googleSignInClient.signInIntent)
            }
        }

        return view
    }

    private val googleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                try {
                    val account = task.getResult(ApiException::class.java)
                    handleGoogleLogin(account)
                } catch (e: ApiException) {
                    setLoadingState(false)
                    // 🔥 THE MAGIC LOG: This will tell us exactly why Google fails!
                    Log.e("GoogleAuth", "Google sign in failed. Error Code: ${e.statusCode}")
                    if (e.statusCode != 12501) { // 12501 just means the user cancelled the dialog
                        Toast.makeText(requireContext(), "Google Auth Error: ${e.statusCode}", Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                setLoadingState(false)
            }
        }

    private fun handleGoogleLogin(account: GoogleSignInAccount) {
        val credential = GoogleAuthProvider.getCredential(account.idToken, null)

        auth.signInWithCredential(credential)
            .addOnSuccessListener { result ->
                val user = result.user!!

                if (!isAdded) return@addOnSuccessListener // 🔥 Crash prevention

                firestore.collection("users").document(user.uid).get()
                    .addOnSuccessListener { doc ->
                        if (!isAdded) return@addOnSuccessListener

                        if (!doc.exists()) {
                            val userData = hashMapOf(
                                "createdAt" to FieldValue.serverTimestamp(),
                                "displayName" to "${account.givenName ?: ""} ${account.familyName ?: ""}",
                                "email" to (account.email ?: ""),
                                "hasTakenAssessment" to false,
                                "isProfileCompleted" to false
                            )
                            firestore.collection("users").document(user.uid).set(userData)
                        }

                        val isProfileCompleted = doc.getBoolean("isProfileCompleted") ?: false

                        if (isProfileCompleted) {
                            Toast.makeText(requireContext(), "Google login successful", Toast.LENGTH_SHORT).show()
                            val intent = Intent(requireContext(), HomeActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            intent.putExtra("uid", user.uid)
                            startActivity(intent)
                        } else {
                            val intent = Intent(requireContext(), UserSetupActivity::class.java)
                            intent.putExtra("uid", user.uid)
                            startActivity(intent)
                        }
                        dismiss()
                    }
            }
            .addOnFailureListener {
                if (!isAdded) return@addOnFailureListener
                setLoadingState(false)
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_SHORT).show()
            }
    }

    // 🔥 Helper to disable buttons while loading
    private fun setLoadingState(isLoading: Boolean) {
        loginBtn.isEnabled = !isLoading
        googleBtn.isEnabled = !isLoading
        loginBtn.text = if (isLoading) "Please wait..." else "Login"
    }

    override fun onDismiss(dialog: android.content.DialogInterface) {
        super.onDismiss(dialog)
        onSheetHidden?.invoke()
    }
}