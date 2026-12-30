package com.callerlens.app.util

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.core.view.WindowInsetsControllerCompat
import com.callerlens.app.CallerLensApp
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.materialswitch.MaterialSwitch

data class AppTheme(
    val id: String,
    val name: String,
    val primaryHex: String,
    val brightHex: String,
    val darkHex: String,
    val softHex: String,
    val bgHex: String,
    val strokeHex: String,
    val textPrimaryHex: String,
    val textSecondaryHex: String,
    val textMutedHex: String,
    val onHeaderSubHex: String
) {
    val primary: Int get() = Color.parseColor(primaryHex)
    val bright: Int get() = Color.parseColor(brightHex)
    val dark: Int get() = Color.parseColor(darkHex)
    val soft: Int get() = Color.parseColor(softHex)
    val bg: Int get() = Color.parseColor(bgHex)
    val stroke: Int get() = Color.parseColor(strokeHex)
    val textPrimary: Int get() = Color.parseColor(textPrimaryHex)
    val textSecondary: Int get() = Color.parseColor(textSecondaryHex)
    val textMuted: Int get() = Color.parseColor(textMutedHex)
    val onHeaderSub: Int get() = Color.parseColor(onHeaderSubHex)
}

object ThemeManager {

    val themes: List<AppTheme> = listOf(
        AppTheme(
            id = "cyan",
            name = "Cyan",
            primaryHex = "#0891B2",
            brightHex = "#06B6D4",
            darkHex = "#0E7490",
            softHex = "#CFFAFE",
            bgHex = "#ECFEFF",
            strokeHex = "#A5F3FC",
            textPrimaryHex = "#083344",
            textSecondaryHex = "#155E75",
            textMutedHex = "#4E7A89",
            onHeaderSubHex = "#CFFAFE"
        ),
        AppTheme(
            id = "ocean",
            name = "Ocean Blue",
            primaryHex = "#2563EB",
            brightHex = "#3B82F6",
            darkHex = "#1D4ED8",
            softHex = "#DBEAFE",
            bgHex = "#EFF6FF",
            strokeHex = "#BFDBFE",
            textPrimaryHex = "#172554",
            textSecondaryHex = "#1E40AF",
            textMutedHex = "#5A739C",
            onHeaderSubHex = "#DBEAFE"
        ),
        AppTheme(
            id = "emerald",
            name = "Emerald",
            primaryHex = "#059669",
            brightHex = "#10B981",
            darkHex = "#047857",
            softHex = "#D1FAE5",
            bgHex = "#ECFDF5",
            strokeHex = "#A7F3D0",
            textPrimaryHex = "#064E3B",
            textSecondaryHex = "#065F46",
            textMutedHex = "#4B7F70",
            onHeaderSubHex = "#D1FAE5"
        ),
        AppTheme(
            id = "teal",
            name = "Teal",
            primaryHex = "#0D9488",
            brightHex = "#14B8A6",
            darkHex = "#0F766E",
            softHex = "#CCFBF1",
            bgHex = "#F0FDFA",
            strokeHex = "#99F6E4",
            textPrimaryHex = "#134E4A",
            textSecondaryHex = "#115E59",
            textMutedHex = "#4E7F7B",
            onHeaderSubHex = "#CCFBF1"
        ),
        AppTheme(
            id = "purple",
            name = "Purple",
            primaryHex = "#7C3AED",
            brightHex = "#8B5CF6",
            darkHex = "#6D28D9",
            softHex = "#EDE9FE",
            bgHex = "#F5F3FF",
            strokeHex = "#DDD6FE",
            textPrimaryHex = "#2E1065",
            textSecondaryHex = "#5B21B6",
            textMutedHex = "#77649E",
            onHeaderSubHex = "#EDE9FE"
        ),
        AppTheme(
            id = "indigo",
            name = "Indigo",
            primaryHex = "#4F46E5",
            brightHex = "#6366F1",
            darkHex = "#4338CA",
            softHex = "#E0E7FF",
            bgHex = "#EEF2FF",
            strokeHex = "#C7D2FE",
            textPrimaryHex = "#1E1B4B",
            textSecondaryHex = "#3730A3",
            textMutedHex = "#64679E",
            onHeaderSubHex = "#E0E7FF"
        ),
        AppTheme(
            id = "rose",
            name = "Rose",
            primaryHex = "#E11D48",
            brightHex = "#F43F5E",
            darkHex = "#BE123C",
            softHex = "#FFE4E6",
            bgHex = "#FFF1F2",
            strokeHex = "#FECDD3",
            textPrimaryHex = "#4C0519",
            textSecondaryHex = "#9F1239",
            textMutedHex = "#9A5B6B",
            onHeaderSubHex = "#FFE4E6"
        ),
        AppTheme(
            id = "amber",
            name = "Amber",
            primaryHex = "#D97706",
            brightHex = "#F59E0B",
            darkHex = "#B45309",
            softHex = "#FEF3C7",
            bgHex = "#FFFBEB",
            strokeHex = "#FDE68A",
            textPrimaryHex = "#451A03",
            textSecondaryHex = "#92400E",
            textMutedHex = "#8D7048",
            onHeaderSubHex = "#FEF3C7"
        ),
        AppTheme(
            id = "orange",
            name = "Orange",
            primaryHex = "#EA580C",
            brightHex = "#F97316",
            darkHex = "#C2410C",
            softHex = "#FFEDD5",
            bgHex = "#FFF7ED",
            strokeHex = "#FED7AA",
            textPrimaryHex = "#431407",
            textSecondaryHex = "#9A3412",
            textMutedHex = "#936652",
            onHeaderSubHex = "#FFEDD5"
        ),
        AppTheme(
            id = "slate",
            name = "Slate",
            primaryHex = "#334155",
            brightHex = "#475569",
            darkHex = "#1E293B",
            softHex = "#E2E8F0",
            bgHex = "#F1F5F9",
            strokeHex = "#CBD5E1",
            textPrimaryHex = "#0F172A",
            textSecondaryHex = "#334155",
            textMutedHex = "#64748B",
            onHeaderSubHex = "#E2E8F0"
        )
    )

    fun current(): AppTheme {
        val id = try {
            CallerLensApp.get().prefs.selectedThemeId
        } catch (_: Exception) {
            "cyan"
        }
        return themes.firstOrNull { it.id == id } ?: themes.first()
    }

    fun applyToActivity(activity: Activity, theme: AppTheme = current()) {
        activity.window.statusBarColor = theme.primary
        activity.window.navigationBarColor = Color.WHITE
        activity.window.decorView.setBackgroundColor(theme.bg)
        WindowInsetsControllerCompat(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = true
        }
    }

    fun headerDrawable(context: Context, theme: AppTheme = current()): GradientDrawable {
        val r = 24f * context.resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(theme.primary)
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r)
        }
    }

    fun outlinedPillDrawable(context: Context, theme: AppTheme = current(), radiusDp: Float = 18f): GradientDrawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.WHITE)
            setStroke((1.5f * d).toInt().coerceAtLeast(1), theme.stroke)
            cornerRadius = radiusDp * d
        }
    }

    fun solidPillDrawable(context: Context, color: Int, radiusDp: Float = 18f): GradientDrawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * d
        }
    }

    fun applyBottomNav(nav: BottomNavigationView, theme: AppTheme = current()) {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        val colors = intArrayOf(theme.dark, theme.textMuted)
        val csl = ColorStateList(states, colors)
        nav.itemIconTintList = csl
        nav.itemTextColor = csl
        nav.itemActiveIndicatorColor = ColorStateList.valueOf(theme.soft)
        nav.setBackgroundColor(Color.WHITE)
    }

    fun styleCard(card: MaterialCardView, theme: AppTheme = current()) {
        card.strokeColor = theme.stroke
    }

    fun stylePrimaryButton(btn: MaterialButton, theme: AppTheme = current()) {
        btn.backgroundTintList = ColorStateList.valueOf(theme.primary)
        btn.setTextColor(Color.WHITE)
    }

    fun styleTonalButton(btn: MaterialButton, theme: AppTheme = current()) {
        btn.backgroundTintList = ColorStateList.valueOf(theme.soft)
        btn.setTextColor(theme.dark)
    }

    fun styleSwitch(sw: MaterialSwitch, theme: AppTheme = current()) {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        sw.trackTintList = ColorStateList(states, intArrayOf(theme.primary, Color.parseColor("#CBD5E1")))
        sw.thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, Color.WHITE))
        sw.setTextColor(theme.textPrimary)
    }

    fun styleChip(chip: Chip, theme: AppTheme = current()) {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        chip.chipBackgroundColor = ColorStateList(states, intArrayOf(theme.soft, Color.WHITE))
        chip.chipStrokeColor = ColorStateList(states, intArrayOf(theme.primary, theme.stroke))
        chip.setTextColor(ColorStateList(states, intArrayOf(theme.dark, theme.textSecondary)))
    }
}
