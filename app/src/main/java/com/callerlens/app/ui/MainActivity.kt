package com.callerlens.app.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.ContactsSyncManager
import com.callerlens.app.data.SpamMessageAnalyzer
import com.callerlens.app.databinding.ActivityMainBinding
import com.callerlens.app.util.PermissionHelper
import com.callerlens.app.util.ThemeManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeTabId: Int = R.id.nav_recents

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState != null) {
            activeTabId = savedInstanceState.getInt(KEY_ACTIVE_TAB, R.id.nav_recents)
        }

        // Size status bar backdrop & bottom nav inset container accurately for BOTH 3-button and gesture nav!
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot) { _, insets ->
            val sysBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.statusBarBg.layoutParams = binding.statusBarBg.layoutParams.apply {
                height = sysBars.top
            }
            binding.mainRoot.setPadding(sysBars.left, 0, sysBars.right, 0)
            binding.bottomNavContainer.setPadding(0, 0, 0, sysBars.bottom)
            insets
        }

        binding.tabRecents.setOnClickListener { switchToTab(R.id.nav_recents) }
        binding.tabDialer.setOnClickListener { switchToTab(R.id.nav_dialer) }
        binding.tabContacts.setOnClickListener { switchToTab(R.id.nav_contacts) }
        binding.tabSettings.setOnClickListener { switchToTab(R.id.nav_settings) }

        applyCurrentTheme()

        if (savedInstanceState == null) {
            showFragment(RecentsFragment())
        }

        autoSyncContactsIfNeeded()
        handleSharedTextIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_ACTIVE_TAB, activeTabId)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleSharedTextIntent(intent)
    }

    private fun handleSharedTextIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return

        val verdict = SpamMessageAnalyzer.analyze(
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

        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton("OK", null)
            .show()
    }

    fun applyCurrentTheme() {
        val theme = ThemeManager.current()
        ThemeManager.applyToActivity(this, theme)
        binding.mainRoot.setBackgroundColor(theme.bg)
        binding.statusBarBg.setBackgroundColor(theme.primary)
        binding.bottomNavContainer.setBackgroundColor(Color.WHITE)
        binding.bottomNavDivider.setBackgroundColor(theme.stroke)
        renderTabSelection()
    }

    private fun renderTabSelection() {
        val theme = ThemeManager.current()
        val radiusPx = 18f * resources.displayMetrics.density

        val tabs: List<Triple<Int, View, ImageView>> = listOf(
            Triple(R.id.nav_recents, binding.indRecents, binding.iconRecents),
            Triple(R.id.nav_dialer, binding.indDialer, binding.iconDialer),
            Triple(R.id.nav_contacts, binding.indContacts, binding.iconContacts),
            Triple(R.id.nav_settings, binding.indSettings, binding.iconSettings)
        )

        for ((id, indicator, icon) in tabs) {
            val selected = id == activeTabId
            if (selected) {
                indicator.background = GradientDrawable().apply {
                    setColor(theme.soft)
                    cornerRadius = radiusPx
                }
                icon.setColorFilter(theme.dark)
            } else {
                indicator.background = null
                icon.setColorFilter(theme.textMuted)
            }
        }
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
        activeTabId = menuItemId
        renderTabSelection()
        val fragment: Fragment = when (menuItemId) {
            R.id.nav_recents -> RecentsFragment()
            R.id.nav_dialer -> DialerFragment()
            R.id.nav_contacts -> ContactsFragment()
            R.id.nav_settings -> SettingsFragment()
            else -> RecentsFragment()
        }
        showFragment(fragment)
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

    companion object {
        private const val KEY_ACTIVE_TAB = "active_tab"
    }
}
