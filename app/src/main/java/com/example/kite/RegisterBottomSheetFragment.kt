package com.example.kite

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.TextWatcher
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class RegisterBottomSheetFragment : BottomSheetDialogFragment() {

    var onSheetShown: (() -> Unit)? = null
    var onSheetHidden: (() -> Unit)? = null
    var onRegisterSuccess: ((uid: String) -> Unit)? = null

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var googleSignInClient: GoogleSignInClient

    private var isPasswordVisible = false
    private var isRePasswordVisible = false
    private var isTermsChecked = false
    private var isPasswordValid = false

    private lateinit var registerBtn: Button
    private lateinit var googleBtn: LinearLayout

    override fun getTheme(): Int = R.style.TransparentBottomSheetDialog

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
            onSheetShown?.invoke()
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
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

        val view = inflater.inflate(R.layout.fragment_register_bottom_sheet, container, false)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(requireContext(), gso)

        val firstNameEt = view.findViewById<EditText>(R.id.etFirstName)
        val lastNameEt = view.findViewById<EditText>(R.id.etLastName)
        val emailEt = view.findViewById<EditText>(R.id.etEmail)
        val passwordEt = view.findViewById<EditText>(R.id.etPassword)
        val rePasswordEt = view.findViewById<EditText>(R.id.etRePassword)
        val togglePasswordIv = view.findViewById<ImageView>(R.id.ivTogglePassword)
        val toggleRePasswordIv = view.findViewById<ImageView>(R.id.ivToggleRePassword)
        val checkboxIv = view.findViewById<ImageView>(R.id.checkbox_terms)
        registerBtn = view.findViewById(R.id.btnRegister)
        googleBtn = view.findViewById(R.id.btnGoogle)
        val passwordContainer = view.findViewById<LinearLayout>(R.id.passwordContainer)
        val tvTerms = view.findViewById<TextView>(R.id.tvTerms)

        val ruleLength = view.findViewById<TextView>(R.id.ruleLength)
        val ruleUppercase = view.findViewById<TextView>(R.id.ruleUppercase)
        val ruleNumber = view.findViewById<TextView>(R.id.ruleNumber)
        val ruleSpecial = view.findViewById<TextView>(R.id.ruleSpecial)

        // 🔥 UX UPGRADE: Hide the rules initially
        val passwordRules = listOf(ruleLength, ruleUppercase, ruleNumber, ruleSpecial)
        passwordRules.forEach { it.visibility = View.GONE }

        // 🔥 Show them only when the user clicks the password field
        passwordEt.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                passwordRules.forEach { it.visibility = View.VISIBLE }
            } else if (passwordEt.text.isNullOrEmpty()) {
                // If they click away and haven't typed anything, hide them again
                passwordRules.forEach { it.visibility = View.GONE }
            }
        }

        togglePasswordIv.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            passwordEt.inputType =
                if (isPasswordVisible) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            passwordEt.setSelection(passwordEt.text.length)
            togglePasswordIv.setImageResource(if (isPasswordVisible) R.drawable.visibility else R.drawable.visibility_off)
        }

        toggleRePasswordIv.setOnClickListener {
            isRePasswordVisible = !isRePasswordVisible
            rePasswordEt.inputType =
                if (isRePasswordVisible) InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            rePasswordEt.setSelection(rePasswordEt.text.length)
            toggleRePasswordIv.setImageResource(if (isRePasswordVisible) R.drawable.visibility else R.drawable.visibility_off)
        }

        val fullText = "I agree to the Terms & Conditions and Privacy Policy."
        val spannableString = SpannableString(fullText)
        val clickableSpan = object : ClickableSpan() {
            override fun onClick(widget: View) {
                fetchAndShowTermsDialog {
                    isTermsChecked = true
                    checkboxIv.setImageResource(R.drawable.check_fill)
                }
            }

            override fun updateDrawState(ds: TextPaint) {
                super.updateDrawState(ds)
                ds.isUnderlineText = true
                ds.color = Color.parseColor("#0000EE")
            }
        }
        val startIndex = fullText.indexOf("Terms")
        spannableString.setSpan(clickableSpan, startIndex, fullText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        tvTerms.text = spannableString
        tvTerms.movementMethod = LinkMovementMethod.getInstance()

        checkboxIv.setOnClickListener {
            fetchAndShowTermsDialog {
                isTermsChecked = !isTermsChecked
                checkboxIv.setImageResource(if (isTermsChecked) R.drawable.check_fill else R.drawable.check_blank)
            }
        }

        passwordEt.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val text = s.toString()
                val lengthOk = text.length >= 8
                val upperOk = text.any { it.isUpperCase() }
                val numberOk = text.any { it.isDigit() }
                val specialOk = text.any { !it.isLetterOrDigit() }

                ruleLength.text = "${if (lengthOk) "\u2713" else "\u2717"} At least 8 characters"
                ruleLength.setTextColor(if (lengthOk) Color.parseColor("#00C853") else Color.RED)

                ruleUppercase.text = "${if (upperOk) "\u2713" else "\u2717"} One uppercase letter"
                ruleUppercase.setTextColor(if (upperOk) Color.parseColor("#00C853") else Color.RED)

                ruleNumber.text = "${if (numberOk) "\u2713" else "\u2717"} One number"
                ruleNumber.setTextColor(if (numberOk) Color.parseColor("#00C853") else Color.RED)

                ruleSpecial.text = "${if (specialOk) "\u2713" else "\u2717"} One special character"
                ruleSpecial.setTextColor(if (specialOk) Color.parseColor("#00C853") else Color.RED)

                isPasswordValid = lengthOk && upperOk && numberOk && specialOk

                val bg = passwordContainer.background
                if (bg is GradientDrawable) {
                    val color = if (isPasswordValid) Color.parseColor("#00C853") else Color.RED
                    bg.setStroke(3, color)
                }
            }
        })

        registerBtn.setOnClickListener {
            val firstName = firstNameEt.text.toString().trim()
            val lastName = lastNameEt.text.toString().trim()
            val email = emailEt.text.toString().trim()
            val password = passwordEt.text.toString().trim()
            val rePassword = rePasswordEt.text.toString().trim()

            if (firstName.isEmpty() || lastName.isEmpty() || email.isEmpty()) {
                Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!isTermsChecked) {
                Toast.makeText(requireContext(), "Please agree to Terms & Conditions", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!isPasswordValid) {
                Toast.makeText(requireContext(), "Password does not meet all criteria", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password != rePassword) {
                Toast.makeText(requireContext(), "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setLoadingState(true)

            auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val uid = result.user!!.uid
                    val userData = hashMapOf(
                        "createdAt" to FieldValue.serverTimestamp(),
                        "displayName" to "$firstName $lastName",
                        "email" to email,
                        "hasTakenAssessment" to false,
                        "isProfileCompleted" to false,
                        "role" to "user"
                    )

                    if (!isAdded) return@addOnSuccessListener

                    firestore.collection("users").document(uid).set(userData)
                        .addOnSuccessListener {
                            if (!isAdded) return@addOnSuccessListener

                            auth.signOut()

                            firstNameEt.text.clear()
                            lastNameEt.text.clear()
                            emailEt.text.clear()
                            passwordEt.text.clear()
                            rePasswordEt.text.clear()
                            isPasswordVisible = false
                            togglePasswordIv.setImageResource(R.drawable.visibility_off)
                            isRePasswordVisible = false
                            toggleRePasswordIv.setImageResource(R.drawable.visibility_off)
                            isTermsChecked = false
                            checkboxIv.setImageResource(R.drawable.check_blank)

                            Toast.makeText(requireContext(), "Registration successful! Please log in.", Toast.LENGTH_LONG).show()

                            dismiss()
                        }
                        .addOnFailureListener {
                            if (isAdded) setLoadingState(false)
                        }
                }
                .addOnFailureListener { e ->
                    if (!isAdded) return@addOnFailureListener
                    setLoadingState(false)
                    if (e is FirebaseAuthUserCollisionException) {
                        Toast.makeText(requireContext(), "The email address is already in use by another account.", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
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

    private val googleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                try {
                    val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                    val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                    auth.signInWithCredential(credential).addOnSuccessListener { res ->
                        val user = res.user!!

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

                                auth.signOut()
                                googleSignInClient.signOut()

                                Toast.makeText(requireContext(), "Account linked! Please log in to continue.", Toast.LENGTH_LONG).show()

                                dismiss()
                            }
                    }.addOnFailureListener {
                        if (isAdded) setLoadingState(false)
                    }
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

    private fun fetchAndShowTermsDialog(onClose: (() -> Unit)? = null) {
        val dialog = Dialog(requireContext())
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_terms)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val tvTermsContent = dialog.findViewById<TextView>(R.id.tvTermsContent)
        val btnClose = dialog.findViewById<Button>(R.id.btnCloseTerms)
        val progressBar = dialog.findViewById<ProgressBar>(R.id.progressBarTerms)

        btnClose.setOnClickListener {
            dialog.dismiss()
            onClose?.invoke()
        }

        dialog.show()

        firestore.collection("terms_and_conditions").get()
            .addOnSuccessListener { documents ->
                progressBar.visibility = View.GONE
                if (!documents.isEmpty) {
                    val termsText = documents.documents[0].getString("text") ?: "No terms content available."
                    tvTermsContent.text = termsText.replace("\\n", "\n")
                } else {
                    tvTermsContent.text = "Terms and conditions not found in database."
                }
            }
            .addOnFailureListener {
                progressBar.visibility = View.GONE
                tvTermsContent.text = "Failed to load terms. Please check your internet connection."
            }
    }

    private fun setLoadingState(isLoading: Boolean) {
        registerBtn.isEnabled = !isLoading
        googleBtn.isEnabled = !isLoading
        registerBtn.text = if (isLoading) "Please wait..." else "Create Account"
    }

    override fun onDismiss(dialog: android.content.DialogInterface) {
        super.onDismiss(dialog)
        onSheetHidden?.invoke()
    }
}