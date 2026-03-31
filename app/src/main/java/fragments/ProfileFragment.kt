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
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.kite.R
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private lateinit var shimmerProfileLayout: com.facebook.shimmer.ShimmerFrameLayout
    private lateinit var profileContentContainer: ConstraintLayout

    private lateinit var avatarContainer: FrameLayout
    private lateinit var avatarLetterTv: TextView
    private lateinit var ivProfilePic: ShapeableImageView
    private lateinit var editAvatarBtn: ImageView
    private lateinit var firstNameTv: TextView
    private lateinit var lastNameTv: TextView
    private lateinit var emailTv: TextView
    private lateinit var topCareerTv: TextView
    private lateinit var logoutBtn: ImageView
    private lateinit var educationLevelTv: TextView
    private lateinit var editProfileBtn: ImageView

    private lateinit var rvCertificates: RecyclerView
    private lateinit var emptyCertTv: TextView

    private val mainViewModel: MainViewModel by activityViewModels()
    private val auth = FirebaseAuth.getInstance()

    private var currentPhotoUri: Uri? = null

    private var currentFirstName = ""
    private var currentLastName = ""
    private var currentEducationLevel = ""

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            Toast.makeText(requireContext(), "Uploading...", Toast.LENGTH_SHORT).show()
            mainViewModel.uploadProfilePicture(it, requireContext().applicationContext)
        }
    }

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && currentPhotoUri != null) {
            Toast.makeText(requireContext(), "Uploading...", Toast.LENGTH_SHORT).show()
            mainViewModel.uploadProfilePicture(currentPhotoUri!!, requireContext().applicationContext)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        shimmerProfileLayout = view.findViewById(R.id.shimmerProfileLayout)
        profileContentContainer = view.findViewById(R.id.profileContentContainer)

        shimmerProfileLayout.startShimmer()

        avatarContainer = view.findViewById(R.id.avatarContainer)
        avatarLetterTv = view.findViewById(R.id.avatarLetterTv)
        ivProfilePic = view.findViewById(R.id.ivProfilePic)
        editAvatarBtn = view.findViewById(R.id.editAvatarBtn)
        firstNameTv = view.findViewById(R.id.firstNameTv)
        lastNameTv = view.findViewById(R.id.lastNameTv)
        emailTv = view.findViewById(R.id.emailTv)
        topCareerTv = view.findViewById(R.id.courseTv)
        logoutBtn = view.findViewById(R.id.logoutBtn)
        educationLevelTv = view.findViewById(R.id.educationLevelTv)
        editProfileBtn = view.findViewById(R.id.editProfileBtn)

        rvCertificates = view.findViewById(R.id.rvCertificates)
        emptyCertTv = view.findViewById(R.id.emptyCertTv)

        logoutBtn.setOnClickListener { showLogoutConfirmationDialog() }
        editAvatarBtn.setOnClickListener { showImagePickerDialog() }
        editProfileBtn.setOnClickListener { showEditProfileDialog() }

        mainViewModel.startUserListener()

        // 🚀 Observe standard user data (Name, Email, Certs, Avatar)
        mainViewModel.userData.observe(viewLifecycleOwner) { data ->
            applyUserData(data)
        }

        // 🚀 NEW: Observe the pre-calculated Career Title from ViewModel!
        mainViewModel.topCareerTitle.observe(viewLifecycleOwner) { title ->
            topCareerTv.text = title
            // Once we have the title, we can safely stop the shimmer!
            stopShimmerAndShowContent()
        }

        mainViewModel.isProfileUpdating.observe(viewLifecycleOwner) { isUpdating ->
            if (isUpdating) {
                startShimmerAndHideContent()
            } else {
                // We rely on topCareerTitle to stop the shimmer so we don't blink early
                // but just in case it takes too long, we can ensure it stops here too.
                stopShimmerAndShowContent()
            }
        }
    }

    private fun startShimmerAndHideContent() {
        profileContentContainer.visibility = View.GONE
        shimmerProfileLayout.visibility = View.VISIBLE
        shimmerProfileLayout.startShimmer()
    }

    private fun stopShimmerAndShowContent() {
        if (shimmerProfileLayout.visibility == View.VISIBLE) {
            shimmerProfileLayout.stopShimmer()
            shimmerProfileLayout.visibility = View.GONE
            profileContentContainer.visibility = View.VISIBLE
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

    @Suppress("UNCHECKED_CAST")
    private fun applyUserData(data: Map<String, Any>) {
        val displayName = data["displayName"] as? String ?: "User"
        val email = data["email"] as? String ?: "No Email"
        val photoUrl = data["photoUrl"] as? String

        currentEducationLevel = data["educationLevel"] as? String ?: "Not specified"

        val nameParts = displayName.trim().split("\\s+".toRegex())
        currentFirstName = nameParts.firstOrNull() ?: "User"
        currentLastName = if (nameParts.size > 1) nameParts.drop(1).joinToString(" ") else ""

        firstNameTv.text = currentFirstName
        lastNameTv.text = currentLastName
        emailTv.text = email
        educationLevelTv.text = currentEducationLevel

        if (!photoUrl.isNullOrEmpty()) {
            ivProfilePic.visibility = View.VISIBLE
            avatarLetterTv.visibility = View.GONE

            val currentLoadedUrl = ivProfilePic.getTag(R.id.ivProfilePic) as? String
            if (currentLoadedUrl != photoUrl && isAdded) {
                Glide.with(requireContext()).load(photoUrl).into(ivProfilePic)
                ivProfilePic.setTag(R.id.ivProfilePic, photoUrl)
            }
        } else {
            ivProfilePic.visibility = View.GONE
            avatarLetterTv.visibility = View.VISIBLE
            val colorHex = AppCache.getAvatarColorHex(currentFirstName)
            avatarLetterTv.text = currentFirstName.firstOrNull()?.uppercase() ?: "U"
            avatarContainer.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorHex))
            ivProfilePic.setTag(R.id.ivProfilePic, null)
        }

        // --- CERTIFICATES ---
        val combinedCerts = mutableListOf<Map<String, String>>()
        val lockedCertsMap = data["certificates"] as? Map<String, Map<String, String>>
        lockedCertsMap?.values?.forEach { combinedCerts.add(it) }

        val oldCertsArray = data["earnedCertificates"] as? List<Map<String, String>> ?: emptyList()
        for (oldCert in oldCertsArray) {
            val title = oldCert["courseName"] ?: continue
            if (combinedCerts.none { it["courseTitle"] == title || it["courseName"] == title }) {
                combinedCerts.add(oldCert)
            }
        }

        if (combinedCerts.isEmpty()) {
            rvCertificates.visibility = View.GONE
            emptyCertTv.visibility = View.VISIBLE
        } else {
            emptyCertTv.visibility = View.GONE
            rvCertificates.visibility = View.VISIBLE
            rvCertificates.adapter = CertificateAdapter(combinedCerts)
        }

        // 🚀 The crazy career fetching logic is completely gone from here!
        // The Fragment just waits for mainViewModel.topCareerTitle to update.
    }

    private fun showEditProfileDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_profile, null)
        val etFirstName = dialogView.findViewById<EditText>(R.id.etEditFirstName)
        val etLastName = dialogView.findViewById<EditText>(R.id.etEditLastName)
        val dropdownEducation = dialogView.findViewById<AutoCompleteTextView>(R.id.dropdownEditEducation)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancelEdit)
        val btnSave = dialogView.findViewById<Button>(R.id.btnSaveEdit)

        etFirstName.setText(currentFirstName)
        etLastName.setText(currentLastName)

        val educationOptions = arrayOf("Highschool", "College", "Gap year", "Undergrad")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, educationOptions)
        dropdownEducation.setAdapter(adapter)

        if (educationOptions.contains(currentEducationLevel)) {
            dropdownEducation.setText(currentEducationLevel, false)
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val newFirst = etFirstName.text.toString().trim()
            val newLast = etLastName.text.toString().trim()
            val newEd = dropdownEducation.text.toString().trim()

            if (newFirst.isEmpty()) {
                Toast.makeText(requireContext(), "First name cannot be empty", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            mainViewModel.updateUserProfile(newFirst, newLast, newEd, requireContext())
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showLogoutConfirmationDialog() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_logout_confirmation, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialogView.findViewById<Button>(R.id.btnCancelLogout).setOnClickListener { dialog.dismiss() }

        dialogView.findViewById<Button>(R.id.btnConfirmLogout).setOnClickListener {
            dialog.dismiss()
            auth.signOut()
            startActivity(Intent(requireContext(), MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
        dialog.show()
    }

    inner class CertificateAdapter(private val certs: List<Map<String, String>>) :
        RecyclerView.Adapter<CertificateAdapter.CertViewHolder>() {

        inner class CertViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val title: TextView = view.findViewById(R.id.tvItemCertTitle)
            val date: TextView = view.findViewById(R.id.tvItemCertDate)

            init {
                view.setOnClickListener {
                    val cert = certs[adapterPosition]

                    val lockedName = cert["issuedToName"] ?: "$currentFirstName $currentLastName".trim()
                    val finalCourseTitle = cert["courseTitle"] ?: cert["courseName"] ?: "Course"

                    val userId = auth.currentUser?.uid ?: "UNKNOWN"

                    val revealDialog = CertificateRevealDialogFragment.newInstance(
                        studentName = lockedName,
                        kiteId = userId,
                        courseTitle = finalCourseTitle,
                        dateEarned = cert["dateEarned"] ?: "Date"
                    )
                    revealDialog.show(parentFragmentManager, "CERT_REVEAL_DIALOG")
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CertViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_profile_certificate, parent, false)
            return CertViewHolder(view)
        }

        override fun onBindViewHolder(holder: CertViewHolder, position: Int) {
            val cert = certs[position]
            holder.title.text = cert["courseTitle"] ?: cert["courseName"] ?: "Unknown Course"
            holder.date.text = cert["dateEarned"] ?: "Unknown Date"
        }

        override fun getItemCount() = certs.size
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