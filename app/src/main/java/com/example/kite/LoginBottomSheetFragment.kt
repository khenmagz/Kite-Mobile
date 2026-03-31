package com.example.kite

import activities.AdminMainActivity
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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
        val forgotPasswordTv = view.findViewById<TextView>(R.id.tvForgotPassword)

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

        forgotPasswordTv.setOnClickListener {
            showForgotPasswordDialog()
        }

        loginBtn.setOnClickListener {
            val email = emailEt.text.toString().trim()
            val password = passwordEt.text.toString().trim()
            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT)
                    .show()
                return@setOnClickListener
            }

            // 🔥 UI OPTIMIZATION: Instantly lock the UI and show loading so it feels snappy!
            setLoadingState(true)

            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val uid = result.user!!.uid

                    if (!isAdded) return@addOnSuccessListener

                    // Instantly clear the fields for security and a cleaner transition
                    emailEt.text.clear()
                    passwordEt.text.clear()
                    isPasswordVisible = false
                    togglePasswordIv.setImageResource(R.drawable.visibility_off)

                    // ⚠️ We MUST check Firestore here to route Admins and Setup Users properly
                    firestore.collection("users").document(uid).get()
                        .addOnSuccessListener { doc ->
                            if (!isAdded) return@addOnSuccessListener

                            val role = doc.getString("role") ?: "user"
                            val isProfileCompleted = doc.getBoolean("isProfileCompleted") ?: false

                            if (role == "admin") {
                                Toast.makeText(requireContext(), "Welcome, Super Admin!", Toast.LENGTH_SHORT).show()
                                val intent = Intent(requireContext(), AdminMainActivity::class.java)
                                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                startActivity(intent)
                            } else {
                                if (isProfileCompleted) {
                                    val intent = Intent(requireContext(), HomeActivity::class.java)
                                    intent.putExtra("uid", uid)
                                    startActivity(intent)
                                } else {
                                    val intent = Intent(requireContext(), UserSetupActivity::class.java)
                                    intent.putExtra("uid", uid)
                                    startActivity(intent)
                                }
                            }
                            dismiss()
                        }
                        .addOnFailureListener {
                            if (isAdded) {
                                setLoadingState(false)
                                Toast.makeText(requireContext(), "Failed to fetch user data.", Toast.LENGTH_SHORT).show()
                            }
                        }
                }
                .addOnFailureListener { e ->
                    if (!isAdded) return@addOnFailureListener
                    setLoadingState(false) // ❌ Unlock UI instantly if it fails
                    when (e) {
                        is FirebaseAuthInvalidUserException -> Toast.makeText(
                            requireContext(),
                            "No account with this email",
                            Toast.LENGTH_SHORT
                        ).show()

                        is FirebaseAuthInvalidCredentialsException -> Toast.makeText(
                            requireContext(),
                            "Invalid password",
                            Toast.LENGTH_SHORT
                        ).show()

                        else -> Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
                    }
                }
        }

        googleBtn.setOnClickListener {
            setLoadingState(true)
            googleSignInClient.signOut().addOnCompleteListener {
                googleLauncher.launch(googleSignInClient.signInIntent)
            }
        }

        return view
    }

    // ... (Your Forgot Password and OTP dialog code remains exactly the same!)
    private fun showForgotPasswordDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_custom_forgot, null)
        val builder = AlertDialog.Builder(requireContext(), R.style.TransparentBottomSheetDialog)
        builder.setView(dialogView)

        val dialog = builder.create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val etEmail = dialogView.findViewById<EditText>(R.id.etDialogEmail)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnDialogCancel)
        val btnSend = dialogView.findViewById<Button>(R.id.btnDialogSend)

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSend.setOnClickListener {
            val email = etEmail.text.toString().trim()
            if (email.isNotEmpty()) {
                sendPasswordResetEmail(email)
                dialog.dismiss()
            } else {
                Toast.makeText(requireContext(), "Email cannot be empty", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    private fun sendPasswordResetEmail(email: String) {
        Toast.makeText(requireContext(), "Sending OTP to your email...", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val url = URL("https:kite-backend-ten.vercel.app/api/sendOtp")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true

                val jsonInputString = JSONObject().apply { put("email", email) }.toString()
                conn.outputStream.use { os ->
                    val input = jsonInputString.toByteArray(Charsets.UTF_8)
                    os.write(input, 0, input.size)
                }

                val responseCode = conn.responseCode
                withContext(Dispatchers.Main) {
                    if (responseCode == 200) {
                        Toast.makeText(requireContext(), "OTP sent! Check your inbox.", Toast.LENGTH_LONG).show()
                        showOtpDialog(email)
                    } else {
                        Toast.makeText(requireContext(), "Failed to send OTP. Code: $responseCode", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showOtpDialog(email: String) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_custom_otp, null)
        val builder = AlertDialog.Builder(requireContext(), R.style.TransparentBottomSheetDialog)
        builder.setView(dialogView)

        val dialog = builder.create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setCancelable(false)

        val etOtp = dialogView.findViewById<EditText>(R.id.etDialogOtp)
        val etNewPassword = dialogView.findViewById<EditText>(R.id.etDialogNewPassword)
        val ivTogglePassword = dialogView.findViewById<ImageView>(R.id.ivToggleDialogPassword)

        val etConfirmPassword = dialogView.findViewById<EditText>(R.id.etDialogConfirmPassword)
        val ivToggleConfirmPassword = dialogView.findViewById<ImageView>(R.id.ivToggleDialogConfirmPassword)

        val tvCritLength = dialogView.findViewById<TextView>(R.id.tvCritLength)
        val tvCritUpper = dialogView.findViewById<TextView>(R.id.tvCritUpper)
        val tvCritNumber = dialogView.findViewById<TextView>(R.id.tvCritNumber)
        val tvCritSpecial = dialogView.findViewById<TextView>(R.id.tvCritSpecial)

        val btnCancel = dialogView.findViewById<Button>(R.id.btnDialogOtpCancel)
        val btnReset = dialogView.findViewById<Button>(R.id.btnDialogOtpReset)

        var isPasswordVisible = false
        ivTogglePassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                etNewPassword.inputType = android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                ivTogglePassword.setImageResource(R.drawable.visibility)
            } else {
                etNewPassword.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                ivTogglePassword.setImageResource(R.drawable.visibility_off)
            }
            etNewPassword.setSelection(etNewPassword.text.length)
        }

        var isConfirmPasswordVisible = false
        ivToggleConfirmPassword.setOnClickListener {
            isConfirmPasswordVisible = !isConfirmPasswordVisible
            if (isConfirmPasswordVisible) {
                etConfirmPassword.inputType = android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                ivToggleConfirmPassword.setImageResource(R.drawable.visibility)
            } else {
                etConfirmPassword.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                ivToggleConfirmPassword.setImageResource(R.drawable.visibility_off)
            }
            etConfirmPassword.setSelection(etConfirmPassword.text.length)
        }

        var isPasswordValid = false
        val colorValid = android.graphics.Color.parseColor("#4CAF50")
        val colorInvalid = android.graphics.Color.parseColor("#999999")

        etNewPassword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val password = s.toString()

                val hasLength = password.length >= 8
                val hasUpper = password.any { it.isUpperCase() }
                val hasNumber = password.any { it.isDigit() }
                val hasSpecial = password.any { !it.isLetterOrDigit() }

                tvCritLength.setTextColor(if (hasLength) colorValid else colorInvalid)
                tvCritUpper.setTextColor(if (hasUpper) colorValid else colorInvalid)
                tvCritNumber.setTextColor(if (hasNumber) colorValid else colorInvalid)
                tvCritSpecial.setTextColor(if (hasSpecial) colorValid else colorInvalid)

                isPasswordValid = hasLength && hasUpper && hasNumber && hasSpecial
            }
        })

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnReset.setOnClickListener {
            val otp = etOtp.text.toString().trim()
            val newPass = etNewPassword.text.toString().trim()
            val confirmPass = etConfirmPassword.text.toString().trim()

            if (otp.length != 6) {
                Toast.makeText(requireContext(), "OTP must be 6 digits", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!isPasswordValid) {
                Toast.makeText(requireContext(), "Please ensure your New Password meets all criteria.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (newPass != confirmPass) {
                Toast.makeText(requireContext(), "Passwords do not match! Please verify.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            verifyOtpAndResetPassword(email, otp, newPass)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun verifyOtpAndResetPassword(email: String, otp: String, newPassword: String) {
        Toast.makeText(requireContext(), "Verifying and updating password...", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val url = URL("https:kite-backend-ten.vercel.app/api/verifyAndReset")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true

                val jsonInputString = JSONObject().apply {
                    put("email", email)
                    put("otp", otp)
                    put("newPassword", newPassword)
                }.toString()

                conn.outputStream.use { os ->
                    val input = jsonInputString.toByteArray(Charsets.UTF_8)
                    os.write(input, 0, input.size)
                }

                val responseCode = conn.responseCode

                val responseMessage = if (responseCode == 200) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "Unknown error"
                }

                withContext(Dispatchers.Main) {
                    if (responseCode == 200) {
                        Toast.makeText(requireContext(), "Password successfully reset! You can now login.", Toast.LENGTH_LONG).show()
                    } else {
                        Log.e("VercelError", "Code: $responseCode, Msg: $responseMessage")
                        Toast.makeText(requireContext(), "Failed: $responseMessage", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Network Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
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
                    Log.e("GoogleAuth", "Google sign in failed. Error Code: ${e.statusCode}")
                    if (e.statusCode != 12501) {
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

                if (!isAdded) return@addOnSuccessListener

                firestore.collection("users").document(user.uid).get()
                    .addOnSuccessListener { doc ->
                        if (!isAdded) return@addOnSuccessListener

                        if (!doc.exists()) {
                            val userData = hashMapOf(
                                "createdAt" to FieldValue.serverTimestamp(),
                                "displayName" to "${account.givenName ?: ""} ${account.familyName ?: ""}",
                                "email" to (account.email ?: ""),
                                "hasTakenAssessment" to false,
                                "isProfileCompleted" to false,
                                "role" to "user"
                            )
                            firestore.collection("users").document(user.uid).set(userData)
                        }

                        val isProfileCompleted = doc.getBoolean("isProfileCompleted") ?: false
                        val role = doc.getString("role") ?: "user"

                        if (role == "admin") {
                            val intent = Intent(requireContext(), AdminMainActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                        } else if (isProfileCompleted) {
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
                    .addOnFailureListener {
                        if (isAdded) setLoadingState(false)
                    }
            }
            .addOnFailureListener {
                if (!isAdded) return@addOnFailureListener
                setLoadingState(false)
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_SHORT).show()
            }
    }

    private fun setLoadingState(isLoading: Boolean) {
        loginBtn.isEnabled = !isLoading
        googleBtn.isEnabled = !isLoading
        // Changed this to feel a bit more premium
        loginBtn.text = if (isLoading) "Authenticating..." else "Login"

        // Optional: If you want to dim the buttons while loading so it looks better
        loginBtn.alpha = if (isLoading) 0.7f else 1.0f
        googleBtn.alpha = if (isLoading) 0.7f else 1.0f
    }

    override fun onDismiss(dialog: android.content.DialogInterface) {
        super.onDismiss(dialog)
        onSheetHidden?.invoke()
    }
}