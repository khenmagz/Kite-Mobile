package com.example.kite

// 🔥 Make sure to import your actual main app activity here!
// import activities.AdminMainActivity // 🚨 Import your Admin Activity here!
import activities.AdminMainActivity
import activities.MainActivity
import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.animation.doOnEnd
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class SplashActivity : AppCompatActivity() {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private var nextScreenIntent: Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val kiteIcon = findViewById<ImageView>(R.id.imageView)
        val title = findViewById<TextView>(R.id.titleSplash)
        val tagline = findViewById<TextView>(R.id.textView2)

        val titleTextView = findViewById<TextView>(R.id.titleSplash)

        titleTextView.post {
            val textBounds = android.graphics.Rect()
            val paint = titleTextView.paint
            paint.getTextBounds(titleTextView.text.toString(), 0, titleTextView.text.length, textBounds)
            titleTextView.height = textBounds.height()
        }

        // 🔥 Start checking the session in the background immediately!
        determineNextScreen()

        // Initial states
        title.alpha = 0f
        tagline.alpha = 0f
        title.scaleX = 0.8f
        title.scaleY = 0.8f
        tagline.scaleX = 0.8f
        tagline.scaleY = 0.8f

        kiteIcon.post {
            val screenCenterX = kiteIcon.rootView.width / 2f
            val screenCenterY = kiteIcon.rootView.height / 2f
            val kiteCenterX = kiteIcon.x + kiteIcon.width / 2f
            val kiteCenterY = kiteIcon.y + kiteIcon.height / 2f

            val startX = screenCenterX - kiteCenterX
            val startY = screenCenterY - kiteCenterY + 400f // start below

            kiteIcon.translationX = startX
            kiteIcon.translationY = startY
            kiteIcon.scaleX = 0.8f
            kiteIcon.scaleY = 0.8f

            // PHASE 1: Slide up with overshoot
            kiteIcon.animate()
                .translationY(0f)
                .scaleX(1.1f)
                .scaleY(1.1f)
                .setDuration(1000)
                .setInterpolator(OvershootInterpolator(1.0f))
                .withEndAction {
                    kiteIcon.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(DecelerateInterpolator()).start()

                    // PHASE 2: Slide left & animate text
                    val slideDuration = 1000L
                    val slideAnimator = ValueAnimator.ofFloat(startX, 0f)
                    slideAnimator.duration = slideDuration
                    slideAnimator.addUpdateListener { anim ->
                        val value = anim.animatedValue as Float
                        kiteIcon.translationX = value

                        val fraction = 1f - (value / startX)
                        kiteIcon.rotation = -8f * fraction

                        title.alpha = fraction
                        title.scaleX = 0.8f + 0.2f * fraction
                        title.scaleY = 0.8f + 0.2f * fraction

                        tagline.alpha = fraction
                        tagline.scaleX = 0.8f + 0.2f * fraction
                        tagline.scaleY = 0.8f + 0.2f * fraction
                    }

                    slideAnimator.doOnEnd {
                        // PHASE 3: Keep splash visible longer for reading
                        kiteIcon.postDelayed({
                            try {
                                val kiteFlyDuration = 1200L
                                val textFadeDuration = 600L

                                kiteIcon.animate().translationX(kiteIcon.rootView.width.toFloat()).rotation(10f).setDuration(kiteFlyDuration).setInterpolator(DecelerateInterpolator()).start()

                                fadeTextLeftToRight(title, textFadeDuration)
                                fadeTextLeftToRight(tagline, textFadeDuration)

                                // 🔥 Animation is done! Use the pre-fetched intent.
                                kiteIcon.postDelayed({
                                    try {
                                        // If network is slow and it's not ready yet, default to Login (MainActivity)
                                        val finalIntent = nextScreenIntent ?: Intent(this, MainActivity::class.java)
                                        startActivity(finalIntent)
                                        overridePendingTransition(R.anim.activity_fade_in, R.anim.activity_fade_out)
                                        finish()
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }, kiteFlyDuration)

                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }, 1200)
                    }
                    slideAnimator.start()
                }
                .start()
        }
    }

    // 🔥 UPGRADED: Now checks for Admin vs User roles!
    private fun determineNextScreen() {
        val user = auth.currentUser
        if (user != null) {
            // They have a session! Check their role and setup status.
            firestore.collection("users").document(user.uid).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        val role = doc.getString("role") ?: "user" // default to user if missing

                        if (role == "admin") {
                            // 🚨 ROUTE ADMINS HERE 🚨
                            // Change "AdminHomeActivity::class.java" to whatever your Admin dashboard is named!
                            nextScreenIntent = Intent(this@SplashActivity, AdminMainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                        } else {
                            // ROUTE USERS HERE
                            val isCompleted = doc.getBoolean("isProfileCompleted") ?: false
                            val destClass = if (isCompleted) HomeActivity::class.java else UserSetupActivity::class.java

                            nextScreenIntent = Intent(this@SplashActivity, destClass).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            }
                        }
                    } else {
                        // Edge case: User is logged in but has no Firestore doc. Send to login/setup.
                        nextScreenIntent = Intent(this@SplashActivity, MainActivity::class.java)
                    }
                }
                .addOnFailureListener {
                    // If no internet or database fails, go to login to be safe
                    nextScreenIntent = Intent(this@SplashActivity, MainActivity::class.java)
                }
        } else {
            // No session. Send to Login (MainActivity)
            nextScreenIntent = Intent(this@SplashActivity, MainActivity::class.java)
        }
    }

    fun fadeTextLeftToRight(textView: TextView, duration: Long) {
        val text = textView.text.toString()
        val spannable = SpannableString(text)
        textView.text = spannable

        val delayPerChar = duration / text.length
        val handler = android.os.Handler(mainLooper)

        for (i in text.indices) {
            handler.postDelayed({
                spannable.setSpan(ForegroundColorSpan(Color.TRANSPARENT), i, i + 1, 0)
                textView.text = spannable
            }, i * delayPerChar)
        }
    }
}