package com.example.kite

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.transition.Slide
import androidx.transition.TransitionManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import fragments.AnalyzingFragment
import fragments.CertificateRevealDialogFragment
import fragments.CoursesFragment
import fragments.CurriculumFragment
import fragments.HomeFragment
import fragments.LessonDetailFragment
import fragments.LoadingAiDialogFragment
import fragments.MailFragment
import fragments.ProfileFragment
import fragments.QuizDialogFragment
import fragments.QuizResultDialogFragment
import fragments.ResultFragment
import fragments.SavingLessonsFragment

class HomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var bottomNavigation: BottomNavigationView

    private val db = FirebaseFirestore.getInstance()
    private var hasTakenAssessment = false
    private var userStatusListener: ListenerRegistration? = null

    private var activeFragment: Fragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_home)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        auth = FirebaseAuth.getInstance()
        bottomNavigation = findViewById(R.id.bottomNavigation)

        startListeningToAssessmentStatus()

        if (savedInstanceState == null) {
            loadRootFragment(HomeFragment())
        }

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    switchFragment(HomeFragment::class.java.simpleName)
                    true
                }

                R.id.nav_courses -> {
                    if (hasTakenAssessment) {
                        switchFragment(CoursesFragment::class.java.simpleName)
                        true
                    } else {
                        showLockedDialog()
                        false
                    }
                }

                R.id.nav_mail -> {
                    switchFragment(MailFragment::class.java.simpleName)
                    true
                }

                R.id.nav_profile -> {
                    switchFragment(ProfileFragment::class.java.simpleName)
                    true
                }

                else -> false
            }
        }

        supportFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentResumed(
                    fm: FragmentManager,
                    fragment: Fragment
                ) {

                    if (fragment is CertificateRevealDialogFragment) {
                        return
                    }
                    if (fragment is AssessmentFragment ||
                        fragment is ResultFragment ||
                        fragment is AnalyzingFragment ||
                        fragment is CurriculumFragment ||
                        fragment is LessonDetailFragment ||
                        fragment is SavingLessonsFragment ||
                        fragment is QuizDialogFragment ||
                        fragment is LoadingAiDialogFragment ||
                        fragment is QuizResultDialogFragment
                    ) {
                        hideBottomNav()
                    } else {
                        showBottomNav()
                    }
                }
            },
            true
        )
    }

    // =====================================================
    // ROOT FRAGMENT LOADER (first load only)
    // =====================================================
    private fun loadRootFragment(fragment: Fragment) {
        activeFragment = fragment
        supportFragmentManager.beginTransaction()
            .add(R.id.fragmentContainer, fragment, fragment.javaClass.simpleName)
            .commit()
    }

    // =====================================================
    // SMART FRAGMENT SWITCHER (NO RELOAD, NO RECREATE)
    // =====================================================
    fun switchFragment(tag: String) {
        val fragManager = supportFragmentManager
        val targetFragment = fragManager.findFragmentByTag(tag)
        if (targetFragment != null) {
            fragManager.fragments.forEach { fragManager.beginTransaction().hide(it).commit() }
            fragManager.beginTransaction().show(targetFragment).commit()
            activeFragment = targetFragment
        } else {
            // If fragment doesn't exist, create & add dynamically
            val newFragment = when(tag) {
                HomeFragment::class.java.simpleName -> HomeFragment()
                CoursesFragment::class.java.simpleName -> CoursesFragment()
                ProfileFragment::class.java.simpleName -> ProfileFragment()
                MailFragment::class.java.simpleName -> MailFragment()
                else -> return
            }
            fragManager.beginTransaction()
                .hide(activeFragment!!)
                .add(R.id.fragmentContainer, newFragment, tag)
                .commit()
            activeFragment = newFragment
        }
    }

    // =====================================================
    // NORMAL REPLACE (For deep navigation like Curriculum)
    // =====================================================
    fun loadFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .addToBackStack(null)
            .commit()
    }

    // =====================================================
    // BOTTOM NAVIGATION ANIMATION
    // =====================================================
    private fun hideBottomNav() {
        if (bottomNavigation.isVisible) {
            val slide = Slide(Gravity.BOTTOM)
            slide.duration = 200
            TransitionManager.beginDelayedTransition(
                bottomNavigation.parent as ViewGroup,
                slide
            )
            bottomNavigation.visibility = View.GONE
        }
    }

    private fun showBottomNav() {
        if (!bottomNavigation.isVisible) {
            val slide = Slide(Gravity.BOTTOM)
            slide.duration = 200
            TransitionManager.beginDelayedTransition(
                bottomNavigation.parent as ViewGroup,
                slide
            )
            bottomNavigation.visibility = View.VISIBLE
        }
    }

    // =====================================================
    // LOCKED COURSES DIALOG
    // =====================================================
    private fun showLockedDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_locked_courses, null)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val btnGoAssessment =
            dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnGoAssessment)
        val btnCancel =
            dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancel)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnGoAssessment.setOnClickListener {
            dialog.dismiss()
            loadFragment(AssessmentFragment())
        }

        dialog.show()
    }

    // =====================================================
    // FIRESTORE LISTENER
    // =====================================================
    private fun startListeningToAssessmentStatus() {
        val userId = auth.currentUser?.uid ?: return

        userStatusListener = db.collection("users")
            .document(userId)
            .addSnapshotListener { document, error ->
                if (error != null) return@addSnapshotListener
                if (document != null && document.exists()) {
                    hasTakenAssessment =
                        document.getBoolean("hasTakenAssessment") ?: false
                }
            }
    }

    // =====================================================
    // NOTIFY MAIN FRAGMENTS
    // =====================================================
    fun notifyMainFragmentsDataChanged() {
        val fragments = listOf(
            HomeFragment::class.java,
            CoursesFragment::class.java,
            ProfileFragment::class.java
        )

        for (fragClass in fragments) {
            val frag =
                supportFragmentManager.findFragmentByTag(fragClass.simpleName)
            // If you have refresh functions in these fragments, you can cast and call them here
        }
    }

    fun selectHomeTab() {
        bottomNavigation.selectedItemId = R.id.nav_home
    }

    override fun onDestroy() {
        super.onDestroy()
        userStatusListener?.remove()
    }
}