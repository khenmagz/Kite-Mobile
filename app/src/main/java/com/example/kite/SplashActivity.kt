package com.example.kite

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


class SplashActivity : AppCompatActivity() {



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

            // Set height to exact text height
            titleTextView.height = textBounds.height()
        }

        startActivity(intent)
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
                .setDuration(1000) // slightly longer
                .setInterpolator(OvershootInterpolator(1.0f))
                .withEndAction {
                    // Settle kite scale
                    kiteIcon.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(500)
                        .setInterpolator(DecelerateInterpolator())
                        .start()

                    // PHASE 2: Slide left & animate text
                    val slideDuration = 1000L // longer slide
                    val slideAnimator = ValueAnimator.ofFloat(startX, 0f)
                    slideAnimator.duration = slideDuration
                    slideAnimator.addUpdateListener { anim ->
                        val value = anim.animatedValue as Float
                        kiteIcon.translationX = value


                        val fraction = 1f - (value / startX)
                        kiteIcon.rotation = -8f * fraction

                        // --- Title staggered fade-in per letter ---
                        title.alpha = fraction
                        title.scaleX = 0.8f + 0.2f * fraction
                        title.scaleY = 0.8f + 0.2f * fraction

                        // Staggered letter effect for tagline
                        val taglineText = tagline.text.toString()
                        val taglineLetters = taglineText.length
                        tagline.alpha = fraction
                        tagline.scaleX = 0.8f + 0.2f * fraction
                        tagline.scaleY = 0.8f + 0.2f * fraction
                    }

                    slideAnimator.doOnEnd {
                        // PHASE 3: Keep splash visible longer for reading
                        kiteIcon.postDelayed({
                            try {
                                val kiteFlyDuration = 1200L // kite flies slowly
                                val textFadeDuration = 600L // texts fade faster

                                // Kite flies to the right
                                kiteIcon.animate()
                                    .translationX(kiteIcon.rootView.width.toFloat()) // move off screen
                                    .rotation(10f)
                                    .setDuration(kiteFlyDuration)
                                    .setInterpolator(DecelerateInterpolator())
                                    .start()

                                // Fade texts left-to-right faster
                                fadeTextLeftToRight(title, textFadeDuration)
                                fadeTextLeftToRight(tagline, textFadeDuration)

                                // Start MainActivity after kite fly duration
                                kiteIcon.postDelayed({
                                    try {
                                        startActivity(Intent(this, MainActivity::class.java))
                                        R.anim.activity_fade_in
                                        R.anim.activity_fade_out
                                        finish()
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }, kiteFlyDuration)

                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }, 1200) // extra pause for reading
                    }
                    slideAnimator.start()

                }
                .start()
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
                spannable.setSpan(
                    ForegroundColorSpan(Color.TRANSPARENT),
                    i, i + 1,
                    0
                )
                textView.text = spannable
            }, i * delayPerChar)
        }
    }

}