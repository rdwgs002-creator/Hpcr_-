package com.game.greenpathmafia

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout

object UiBuilders {
    fun createRoleToggle(
        context: Context,
        label: String,
        initial: Boolean,
        onChanged: (Boolean) -> Unit
    ): CheckBox {
        return CheckBox(context).apply {
            text = label
            isChecked = initial
            setTextColor(Color.WHITE)
            setOnCheckedChangeListener { _, checked -> onChanged(checked) }
        }
    }

    fun createStyledButton(
        context: Context,
        label: String,
        bgHex: String,
        soundEffects: SoundEffects,
        onClick: () -> Unit
    ): Button {
        return Button(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 13f
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 22f
                setStroke(2, Color.parseColor("#69F0AE"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(8, 6, 8, 6)
            }
            setOnClickListener {
                soundEffects.playClick()
                onClick()
            }
        }
    }

    fun createGlassCardDrawable(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor("#E60B2219"))
            cornerRadius = 32f
            setStroke(3, Color.parseColor("#69F0AE"))
        }
    }
}
