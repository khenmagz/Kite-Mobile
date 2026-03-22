package fragments

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.example.kite.R
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CertificateRevealDialogFragment : DialogFragment() {

    override fun onStart() {
        super.onStart()
        val width = (resources.displayMetrics.widthPixels * 0.95).toInt()
        dialog?.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_certificate_reveal_dialog, container, false)
        dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        // Make dialog wider on screen
        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val studentName = arguments?.getString("student_name") ?: "KITE Student"
        val kiteId = arguments?.getString("kite_id") ?: "UNKNOWN"
        val courseTitle = arguments?.getString("course_title") ?: "Technology Course"
        val dateEarned = arguments?.getString("date_earned") ?: "Today"

        // Find the text views inside the included certificate layout
        val tvName = view.findViewById<TextView>(R.id.tvCertName)
        val tvKiteId = view.findViewById<TextView>(R.id.tvCertKiteId)
        val tvDesc = view.findViewById<TextView>(R.id.tvCertDescription)
        val tvDate = view.findViewById<TextView>(R.id.tvCertDate)

        // 🔥 This is the exact layout we want to turn into an image!
        val certificateContainer = view.findViewById<View>(R.id.certificateExportContainer)

        // Set the dynamic text!
        tvName.text = studentName
        tvKiteId.text = "Kite ID No. : $kiteId"
        tvDate.text = "Presented this $dateEarned."

        tvDesc.text = "for successfully completing the rigorous foundational training in Technology and demonstrating proficiency in the core concepts of $courseTitle."

        // Handle Buttons
        val btnClose = view.findViewById<MaterialButton>(R.id.btnCloseReveal)
        val btnDownload = view.findViewById<MaterialButton>(R.id.btnDownloadCert)

        btnClose.setOnClickListener { dismiss() }

        btnDownload.setOnClickListener {
            btnDownload.isEnabled = false // Prevent double-clicking
            Toast.makeText(requireContext(), "Saving to Gallery...", Toast.LENGTH_SHORT).show()

            // Generate and save the image in the background so the app doesn't freeze
            CoroutineScope(Dispatchers.IO).launch {
                val bitmap = getBitmapFromView(certificateContainer)
                val success = saveBitmapToGallery(bitmap, courseTitle)

                withContext(Dispatchers.Main) {
                    btnDownload.isEnabled = true
                    if (success) {
                        Toast.makeText(requireContext(), "Saved! Check your photo gallery.", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(requireContext(), "Failed to save image.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        return view
    }

    // ==========================================
    // 🔥 IMAGE EXPORT MAGIC
    // ==========================================

    // 1. Takes a "Screenshot" of the specific XML View
    private fun getBitmapFromView(view: View): Bitmap {
        // Create a blank image with the exact width and height of our certificate layout
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        // Create a canvas that will draw onto our blank image
        val canvas = Canvas(bitmap)
        // Force the layout to draw itself onto the canvas
        view.draw(canvas)
        return bitmap
    }

    // 2. Saves that image directly to the phone's public pictures folder
    private fun saveBitmapToGallery(bitmap: Bitmap, courseTitle: String): Boolean {
        val cleanTitle = courseTitle.replace(" ", "_").replace("/", "")
        val filename = "KITE_Certificate_${cleanTitle}_${System.currentTimeMillis()}.jpg"

        val resolver = requireContext().contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            // This safely puts it in a "KITE" folder inside the phone's Pictures directory (Android 10+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/KITE")
                put(MediaStore.MediaColumns.IS_PENDING, 1) // Tell Android we are still writing to it
            }
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return false

        return try {
            resolver.openOutputStream(uri)?.use { outputStream ->
                // Compress the image into a high-quality JPEG
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, outputStream)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0) // Tell Android we are finished!
                resolver.update(uri, contentValues, null, null)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            // If it failed, try to delete the broken file we started making
            resolver.delete(uri, null, null)
            false
        }
    }

    companion object {
        fun newInstance(studentName: String, kiteId: String, courseTitle: String, dateEarned: String): CertificateRevealDialogFragment {
            val args = Bundle().apply {
                putString("student_name", studentName)
                putString("kite_id", kiteId)
                putString("course_title", courseTitle)
                putString("date_earned", dateEarned)
            }
            return CertificateRevealDialogFragment().apply { arguments = args }
        }
    }
}