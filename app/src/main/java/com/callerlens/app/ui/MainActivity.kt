package com.callerlens.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.ContactsSyncManager
import com.callerlens.app.databinding.ActivityMainBinding
import com.callerlens.app.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            showFragment(DialerFragment())
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_dialer -> DialerFragment()
                R.id.nav_contacts -> ContactsFragment()
                R.id.nav_recents -> RecentsFragment()
                R.id.nav_settings -> SettingsFragment()
                else -> DialerFragment()
            }
            showFragment(fragment)
            true
        }

        // Auto-sync contacts in background on launch if permitted and stale (> 15 min) or empty
        autoSyncContactsIfNeeded()
    }

    private fun autoSyncContactsIfNeeded() {
        if (!PermissionHelper.hasContactsPermission(this)) return
        val app = CallerLensApp.get()
        val stale = (System.currentTimeMillis() - app.prefs.lastContactsSyncAt) > 15 * 60 * 1000L
        if (stale || app.database.getSyncedContactsCount() == 0) {
            lifecycleScope.launch(Dispatchers.IO) {
                ContactsSyncManager.sync(this@MainActivity, app.database, app.prefs)
            }
        }
    }

    fun switchToTab(menuItemId: Int) {
        binding.bottomNav.selectedItemId = menuItemId
    }

    fun openDirectoryScreen() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, DirectoryFragment())
            .addToBackStack("directory")
            .commit()
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
