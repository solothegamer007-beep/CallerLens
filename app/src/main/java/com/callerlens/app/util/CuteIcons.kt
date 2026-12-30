package com.callerlens.app.util

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.ImageView
import androidx.annotation.DrawableRes
import com.callerlens.app.R

data class CuteContactIcon(
    val key: String,
    val label: String,
    @DrawableRes val resId: Int,
    val bgColor: Int
)

object CuteIcons {

    val all: List<CuteContactIcon> = listOf(
        CuteContactIcon("person", "Friend", R.drawable.ic_cute_person, Color.parseColor("#0891B2")),
        CuteContactIcon("family", "Family", R.drawable.ic_cute_family, Color.parseColor("#E11D48")),
        CuteContactIcon("home", "Home", R.drawable.ic_cute_home, Color.parseColor("#16A34A")),
        CuteContactIcon("work", "Work", R.drawable.ic_cute_work, Color.parseColor("#2563EB")),
        CuteContactIcon("star", "VIP", R.drawable.ic_cute_star, Color.parseColor("#D97706")),
        CuteContactIcon("shop", "Shop", R.drawable.ic_cute_shop, Color.parseColor("#7C3AED")),
        CuteContactIcon("medical", "Doctor", R.drawable.ic_cute_medical, Color.parseColor("#DC2626")),
        CuteContactIcon("car", "Driver", R.drawable.ic_cute_car, Color.parseColor("#0D9488"))
    )

    fun byKey(key: String?): CuteContactIcon =
        all.firstOrNull { it.key == key } ?: all.first()

    fun applyToImageView(imageView: ImageView, key: String?) {
        val icon = byKey(key)
        imageView.setImageResource(icon.resId)
        imageView.setColorFilter(Color.WHITE)
        imageView.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(icon.bgColor)
        }
    }
}
