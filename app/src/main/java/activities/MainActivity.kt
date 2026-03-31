package activities

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import com.example.kite.HomeActivity
import com.example.kite.LoginBottomSheetFragment
import com.example.kite.R
import com.example.kite.RegisterBottomSheetFragment
import com.example.kite.UserSetupActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private lateinit var kiteIcon: ImageView
    private lateinit var titleTextView: TextView
    private lateinit var subtitleTextView: TextView
    private lateinit var dimOverlay: View

    private var originalX = 0f
    private var originalY = 0f

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        kiteIcon = findViewById(R.id.imageView3)
        titleTextView = findViewById(R.id.textView3)
        subtitleTextView = findViewById(R.id.textView4)
        dimOverlay = findViewById(R.id.dimOverlay)

        dimOverlay.visibility = View.GONE

        kiteIcon.post {
            originalX = kiteIcon.x
            originalY = kiteIcon.y

            kiteIcon.translationX = -kiteIcon.width.toFloat()
            kiteIcon.animate()
                .translationX(0f)
                .setDuration(600)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        findViewById<Button>(R.id.register_button).setOnClickListener {
            val bottomSheet = RegisterBottomSheetFragment()

            bottomSheet.onSheetShown = { highlightKiteAndHideText(extraOffset = 260f) }
            bottomSheet.onSheetHidden = { restoreKiteAndText() }

            // 🔹 Handle registration success
            bottomSheet.onRegisterSuccess = { uid ->
                checkProfileAndNavigate(uid)
            }

            bottomSheet.show(supportFragmentManager, "registerBottomSheet")
        }

        findViewById<Button>(R.id.login_button).setOnClickListener {
            val loginSheet = LoginBottomSheetFragment()

            loginSheet.onSheetShown = { highlightKiteAndHideText() }
            loginSheet.onSheetHidden = { restoreKiteAndText() }

            // 🔹 Handle login success
            loginSheet.onLoginSuccess = { uid ->
                checkProfileAndNavigate(uid)
            }

            loginSheet.show(supportFragmentManager, "loginBottomSheet")
        }

        titleTextView.post {
            val textBounds = Rect()
            val paint = titleTextView.paint
            paint.getTextBounds(
                titleTextView.text.toString(),
                0,
                titleTextView.text.length,
                textBounds
            )
            titleTextView.height = textBounds.height()
        }
    }

    // 🔹 Centralized navigation after login/register
    private fun checkProfileAndNavigate(uid: String) {
        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val isCompleted = doc.getBoolean("isProfileCompleted") ?: false

                // 🚨 REPLACE YourHomeActivity::class.java WITH YOUR ACTUAL MAIN APP ACTIVITY! 🚨
                val destination = if (isCompleted) HomeActivity::class.java else UserSetupActivity::class.java

                startActivity(Intent(this, destination).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
            }
    }

    private fun highlightKiteAndHideText(extraOffset: Float = 0f) {
        dimOverlay.alpha = 0f
        dimOverlay.visibility = View.VISIBLE
        dimOverlay.animate().alpha(1f).setDuration(300).start()

        val rootLayout = findViewById<ConstraintLayout>(R.id.rootLayout)

        kiteIcon.post {
            val centerX = (rootLayout.width - kiteIcon.width) / 2f
            val baseY = rootLayout.height * 0.22f
            val targetY = baseY - extraOffset

            kiteIcon.animate()
                .x(centerX)
                .y(targetY)
                .setDuration(400)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        titleTextView.animate().alpha(0f).setDuration(300).start()
        subtitleTextView.animate().alpha(0f).setDuration(300).start()
    }

    private fun restoreKiteAndText() {
        dimOverlay.animate().alpha(0f).setDuration(300).withEndAction {
            dimOverlay.visibility = View.GONE
        }.start()

        kiteIcon.animate()
            .x(originalX)
            .y(originalY)
            .setDuration(400)
            .setInterpolator(DecelerateInterpolator())
            .start()

        titleTextView.animate().alpha(1f).setDuration(300).start()
        subtitleTextView.animate().alpha(1f).setDuration(300).start()
    }
}
