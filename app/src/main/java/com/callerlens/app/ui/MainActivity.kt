package com.callerlens.app.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.ContactsSyncManager
import com.callerlens.app.databinding.ActivityMainBinding
import com.callerlens.app.util.PermissionHelper
import com.callerlens.app.util.ThemeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge layout adapts smoothly to BOTH swipe gesture bar and 3-button navigation bar!
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyCurrentTheme()

        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot) { _, insets ->
            val sysBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.mainRoot.setPadding(sysBars.left, sysBars.top, sysBars.right, 0)
            // Apply exact bottom gesture/button bar padding directly inside bottomNavContainer
            binding.bottomNavContainer.setPadding(0, 0, 0, sysBars.bottom)
            insets
        }

        // Launch directly onto All Calls page first!
        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.nav_recents
            showFragment(RecentsFragment())
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_recents -> RecentsFragment()
                R.id.nav_dialer -> DialerFragment()
                R.id.nav_contacts -> ContactsFragment()
                R.id.nav_settings -> SettingsFragment()
                else -> RecentsFragment()
            }
            showFragment(fragment)
            true
        }

        autoSyncContactsIfNeeded()
        handleSharedTextIntent(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleSharedTextIntent(intent)
    }

    private fun handleSharedTextIntent(intent: android.content.Intent?) {
        if (intent?.action != android.content.Intent.ACTION_SEND || intent.type != "text/plain") return
        val text = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return

        val verdict = com.callerlens.app.data.SpamMessageAnalyzer.analyze(
            sender = "Shared Message",
            body = text,
            isKnownContact = false,
            isBlockedSender = false
        )
        if (verdict.isSpam) {
            CallerLensApp.get().database.logSpamMessage("Shared SMS", text.take(240), verdict.reason, verdict.score)
        }
        val title = if (verdict.isSpam) "⚠ SPAM / SCAM ALERT (${verdict.score}/100)" else "✓ Looks Safe (${verdict.score}/100)"
        val body = if (verdict.isSpam) "Reasons:\n${verdict.reason}\n\nMessage:\n$text"
        else "No common scam or phishing patterns found.\n\nMessage:\n$text"

        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton("OK", null)
            .show()
    }

    fun applyCurrentTheme() {
        val theme = ThemeManager.current()
        ThemeManager.applyToActivity(this, theme)
        binding.mainRoot.setBackgroundColor(theme.bg)
        binding.bottomNavContainer.setBackgroundColor(android.graphics.Color.WHITE)
        binding.bottomNavDivider.setBackgroundColor(theme.stroke)
        ThemeManager.applyBottomNav(binding.bottomNav, theme)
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
