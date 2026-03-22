package activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import com.example.kite.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import fragments.AdminDashboardFragment
import fragments.AdminEditFragment
import fragments.AdminProfileFragment
import fragments.AdminSettingsFragment

class AdminMainActivity : AppCompatActivity() {

    private lateinit var bottomNavigationView: BottomNavigationView
    private var activeFragment: Fragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Setup Edge-to-Edge UI to match HomeActivity
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_admin_main)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        bottomNavigationView = findViewById(R.id.adminBottomNav)

        // Initial Load
        if (savedInstanceState == null) {
            loadRootFragment(AdminDashboardFragment())
        }

        bottomNavigationView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_admin_dashboard -> {
                    switchFragment(AdminDashboardFragment::class.java.simpleName)
                    true
                }
                R.id.nav_admin_edit -> {
                    switchFragment(AdminEditFragment::class.java.simpleName)
                    true
                }
                R.id.nav_admin_settings -> {
                    switchFragment(AdminSettingsFragment::class.java.simpleName)
                    true
                }
                R.id.nav_admin_profile -> {
                    switchFragment(AdminProfileFragment::class.java.simpleName)
                    true
                }
                else -> false
            }
        }
    }

    // =====================================================
    // ROOT FRAGMENT LOADER (first load only)
    // =====================================================
    private fun loadRootFragment(fragment: Fragment) {
        activeFragment = fragment
        supportFragmentManager.beginTransaction()
            .add(R.id.adminFragmentContainer, fragment, fragment.javaClass.simpleName)
            .commit()
    }

    // =====================================================
    // SMART FRAGMENT SWITCHER (NO RELOAD, NO RECREATE)
    // =====================================================
    private fun switchFragment(tag: String) {
        val fragManager = supportFragmentManager
        val targetFragment = fragManager.findFragmentByTag(tag)

        if (targetFragment != null) {
            fragManager.fragments.forEach { fragManager.beginTransaction().hide(it).commit() }
            fragManager.beginTransaction().show(targetFragment).commit()
            activeFragment = targetFragment
        } else {
            // If fragment doesn't exist, create & add dynamically
            val newFragment = when(tag) {
                AdminDashboardFragment::class.java.simpleName -> AdminDashboardFragment()
                AdminEditFragment::class.java.simpleName -> AdminEditFragment()
                AdminSettingsFragment::class.java.simpleName -> AdminSettingsFragment()
                AdminProfileFragment::class.java.simpleName -> AdminProfileFragment()
                else -> return
            }
            fragManager.beginTransaction()
                .hide(activeFragment!!)
                .add(R.id.adminFragmentContainer, newFragment, tag)
                .commit()
            activeFragment = newFragment
        }
    }
}