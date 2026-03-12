package com.example.kite

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.sin

class UserSetupActivity : AppCompatActivity() {

    private lateinit var kiteLogo: View
    private lateinit var subtitle: View
    private lateinit var continueText: View
    private lateinit var rootLayout: View

    private var kiteFloatAnimator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_user_setup)

        kiteLogo = findViewById(R.id.imageView2)
        subtitle = findViewById(R.id.textView)
        continueText = findViewById(R.id.continueText)
        rootLayout = findViewById(R.id.main)

        kiteLogo.post {
            // Start off-screen and tilted
            kiteLogo.translationY = resources.displayMetrics.heightPixels.toFloat()
            kiteLogo.rotation = 25f

            // Fly up + straighten
            kiteLogo.animate()
                .translationY(0f)
                .rotation(0f)
                .setDuration(1200)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    // Fade in subtitle
                    subtitle.animate()
                        .alpha(1f)
                        .setDuration(600)
                        .withEndAction {
                            // Start kite floating
                            startKiteFloat(kiteLogo)
                            // Fade in "Tap to continue" text
                            continueText.animate()
                                .alpha(1f)
                                .setDuration(600)
                                .start()
                        }
                        .start()
                }
                .start()
        }

        // Tap anywhere on the screen
        rootLayout.setOnClickListener {
            // Fade out subtitle and continue text
            rootLayout.isClickable = false

            subtitle.animate().alpha(0f).setDuration(300).start()
            continueText.animate().alpha(0f).setDuration(300).start()

            kiteFloatAnimator?.cancel()

            kiteLogo.animate()
                .translationY(-resources.displayMetrics.heightPixels.toFloat())
                .rotation(-10f)
                .setDuration(800)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    showFristSetupFragment()
                }
                .start()
        }
    }

    private fun startKiteFloat(view: View) {
        val animator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat())
        animator.duration = 3500
        animator.repeatCount = ValueAnimator.INFINITE
        animator.repeatMode = ValueAnimator.RESTART
        animator.interpolator = LinearInterpolator()

        val amplitudeY = 20f
        val amplitudeX = 10f

        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Float
            val offsetY = -sin(value.toDouble()).toFloat() * amplitudeY
            val offsetX = sin((value / 2).toDouble()).toFloat() * amplitudeX

            view.translationY = offsetY
            view.translationX = offsetX
        }

        kiteFloatAnimator = animator
        animator.start()
    }

    private fun showFristSetupFragment() {
        val container = findViewById<View>(R.id.fragmentContainer)
        container.visibility = View.VISIBLE

        supportFragmentManager.beginTransaction()
            .setCustomAnimations(
                R.anim.slide_up,
                R.anim.fade_out
            )
            .replace(R.id.fragmentContainer, FristSetupFragment())
            .commit()
    }


}
