package fragments

import activities.MainActivity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.bumptech.glide.Glide
import com.cloudinary.Cloudinary
import com.cloudinary.utils.ObjectUtils
import com.example.kite.R
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private lateinit var avatarContainer: FrameLayout
    private lateinit var avatarLetterTv: TextView
    private lateinit var ivProfilePic: ShapeableImageView
    private lateinit var editAvatarBtn: ImageView
    private lateinit var firstNameTv: TextView
    private lateinit var lastNameTv: TextView
    private lateinit var emailTv: TextView
    private lateinit var topCareerTv: TextView
    private lateinit var logoutBtn: ImageView

    private val mainViewModel: MainViewModel by activityViewModels()
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // 🔥 Initialize Cloudinary
    private val cloudinary = Cloudinary(mapOf(
        "cloud_name" to "di2nngy2w", // Replace these!
        "api_key" to "YOUR_API_KEY",
        "api_secret" to "YOUR_API_SECRET"
    ))

    private var currentPhotoUri: Uri? = null

    // Launcher for Gallery
    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { uploadImageToCloudinary(it) }
    }

    // Launcher for Camera
    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && currentPhotoUri != null) {
            uploadImageToCloudinary(currentPhotoUri!!)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        avatarContainer = view.findViewById(R.id.avatarContainer)
        avatarLetterTv = view.findViewById(R.id.avatarLetterTv)
        ivProfilePic = view.findViewById(R.id.ivProfilePic)
        editAvatarBtn = view.findViewById(R.id.editAvatarBtn)
        firstNameTv = view.findViewById(R.id.firstNameTv)
        lastNameTv = view.findViewById(R.id.lastNameTv)
        emailTv = view.findViewById(R.id.emailTv)
        topCareerTv = view.findViewById(R.id.courseTv)
        logoutBtn = view.findViewById(R.id.logoutBtn)

        logoutBtn.setOnClickListener { showLogoutConfirmationDialog() }

        // 🔥 Open the choice dialog when they click the camera icon!
        editAvatarBtn.setOnClickListener {
            showImagePickerDialog()
        }

        mainViewModel.startUserListener()
        mainViewModel.userData.observe(viewLifecycleOwner) { data ->
            applyUserData(data)
        }
    }

    private fun showImagePickerDialog() {
        val options = arrayOf("Take Photo", "Choose from Gallery")
        AlertDialog.Builder(requireContext())
            .setTitle("Profile Picture")
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> openCamera()
                    1 -> openGallery()
                }
            }
            .show()
    }

    private fun openGallery() {
        galleryLauncher.launch("image/*")
    }

    private fun openCamera() {
        try {
            val photoFile = createImageFile()
            // Make sure your authority matches your package name in AndroidManifest!
            currentPhotoUri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.provider",
                photoFile
            )
            cameraLauncher.launch(currentPhotoUri)
        } catch (ex: Exception) {
            Toast.makeText(requireContext(), "Error opening camera", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createImageFile(): File {
        val timeStamp: String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val storageDir: File? = requireContext().getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        return File.createTempFile("JPEG_${timeStamp}_", ".jpg", storageDir)
    }

    private fun applyUserData(data: Map<String, Any>) {
        val displayName = data["displayName"] as? String ?: "User"
        val email = data["email"] as? String ?: "No Email"
        val photoUrl = data["photoUrl"] as? String

        val nameParts = displayName.trim().split("\\s+".toRegex())
        val firstName = nameParts.firstOrNull() ?: "User"
        val lastName = if (nameParts.size > 1) nameParts.drop(1).joinToString(" ") else ""

        firstNameTv.text = firstName
        lastNameTv.text = lastName
        emailTv.text = email

        // Update UI based on if they have a photo or not
        if (!photoUrl.isNullOrEmpty()) {
            ivProfilePic.visibility = View.VISIBLE
            avatarLetterTv.visibility = View.GONE
            Glide.with(this).load(photoUrl).into(ivProfilePic)
        } else {
            ivProfilePic.visibility = View.GONE
            avatarLetterTv.visibility = View.VISIBLE
            val colorHex = AppCache.getAvatarColorHex(firstName)
            avatarLetterTv.text = firstName.firstOrNull()?.uppercase() ?: "U"
            avatarContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorHex))
        }

        val topCareerId = data["topCareer"] as? String ?: ""
        if (topCareerId.isNotEmpty()) {
            mainViewModel.getCategoryData(topCareerId) { categoryData ->
                if (!isAdded) return@getCategoryData
                topCareerTv.text = categoryData?.get("title") as? String ?: topCareerId
            }
        } else {
            topCareerTv.text = "Not specified"
        }
    }

    private fun uploadImageToCloudinary(imageUri: Uri) {
        Toast.makeText(requireContext(), "Uploading...", Toast.LENGTH_SHORT).show()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val inputStream = requireContext().contentResolver.openInputStream(imageUri)

                // 🔥 Replace "YOUR_UNSIGNED_PRESET" with your actual Cloudinary upload preset!
                val uploadResult = cloudinary.uploader().unsignedUpload(
                    inputStream,
                    "kite_avatars",
                    ObjectUtils.emptyMap()
                )

                val secureUrl = uploadResult["secure_url"] as String

                withContext(Dispatchers.Main) {
                    savePhotoUrlToFirestore(secureUrl)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Upload failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun savePhotoUrlToFirestore(url: String) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId)
            .update("photoUrl", url)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Profile picture updated!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Failed to save.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showLogoutConfirmationDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_logout_confirmation, null)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogView.findViewById<Button>(R.id.btnCancelLogout).setOnClickListener { dialog.dismiss() }

        dialogView.findViewById<Button>(R.id.btnConfirmLogout).setOnClickListener {
            dialog.dismiss()
            auth.signOut()
            startActivity(
                Intent(requireContext(), MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
        }

        dialog.show()
    }

    object AppCache {
        fun getAvatarColorHex(name: String): String {
            val colors = listOf(
                "#F44336","#E91E63","#9C27B0","#673AB7",
                "#3F51B5","#2196F3","#00BCD4","#009688",
                "#4CAF50","#FF9800","#FF5722"
            )
            val index = abs(name.hashCode()) % colors.size
            return colors[index]
        }
    }
}