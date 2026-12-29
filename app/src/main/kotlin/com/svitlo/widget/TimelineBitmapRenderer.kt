package com.svitlo.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import com.svitlo.core.SlotState

object TimelineBitmapRenderer {
    fun render(
        context: Context,
        slots: List<SlotState>,
        currentSlotIndex: Int?,
        widthPx: Int = 900,
        heightPx: Int = 100,
        isGlass: Boolean = true,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val colorOn = ContextCompat.getColor(
            context,
            if (isGlass) R.color.glass_slot_on else R.color.slot_on,
        )
        val colorOff = ContextCompat.getColor(
            context,
            if (isGlass) R.color.glass_outage_red else R.color.nothing_red,
        )
        val colorMaybe = ContextCompat.getColor(
            context,
            if (isGlass) R.color.glass_maybe_off else R.color.maybe_off,
        )
        val colorText = ContextCompat.getColor(
            context,
            if (isGlass) R.color.glass_timeline_label else R.color.widget_text_secondary,
        )
        val colorMarker = ContextCompat.getColor(
            context,
            if (isGlass) R.color.glass_text_primary else R.color.widget_text_primary,
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val barTop = 10f
        val barBottom = heightPx - 36f
        val gap = 4f
        val totalSlots = 48
        val segWidth = (widthPx - gap * (totalSlots - 1)) / totalSlots
        val radius = if (isGlass) 6f else 5f

        for (i in 0 until totalSlots) {
            val state = slots.getOrElse(i) { SlotState.ON }
            paint.color = when (state) {
                SlotState.ON -> colorOn
                SlotState.OFF -> colorOff
                SlotState.MAYBE_OFF -> colorMaybe
            }
            val left = i * (segWidth + gap)
            val rect = RectF(left, barTop, left + segWidth, barBottom)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        if (currentSlotIndex != null && currentSlotIndex in 0 until totalSlots) {
            val markerX = currentSlotIndex * (segWidth + gap) + segWidth / 2f
            paint.color = colorMarker
            val markerRect = RectF(markerX - 2.5f, 0f, markerX + 2.5f, barBottom + 6f)
            canvas.drawRoundRect(markerRect, 3f, 3f, paint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorText
            textSize = 22f
            typeface = Typeface.MONOSPACE
        }
        val labels = listOf(0 to "00", 12 to "06", 24 to "12", 36 to "18", 48 to "24")
        for ((idx, label) in labels) {
            val x = when (idx) {
                0 -> 0f
                48 -> widthPx - textPaint.measureText(label)
                else -> idx * (segWidth + gap) - textPaint.measureText(label) / 2f
            }
            canvas.drawText(label, x, heightPx - 6f, textPaint)
        }

        return bitmap
    }
}
