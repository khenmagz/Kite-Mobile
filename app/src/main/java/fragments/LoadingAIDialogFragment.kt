package fragments

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import androidx.fragment.app.DialogFragment
import com.example.kite.R

class LoadingAiDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        isCancelable = false // Prevent closing by tapping outside

        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_loading_ai, null)

        val loadingDialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        loadingDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        loadingDialog.window?.attributes?.windowAnimations = R.style.CustomDialogAnimation

        return loadingDialog
    }
}