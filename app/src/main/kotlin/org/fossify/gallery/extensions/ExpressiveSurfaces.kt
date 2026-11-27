package org.fossify.gallery.extensions

import android.content.res.ColorStateList
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor

fun View.updateExpressiveSurfaces() {
    val background = context.getProperBackgroundColor()
    val accent = context.getProperPrimaryColor()
    val colors = intArrayOf(accent, ColorUtils.blendARGB(background, accent, 0.14f))
    val states = arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf())

    fun tint(view: View) {
        if (view.tag == "expressive-tonal-surface") view.backgroundTintList = ColorStateList(states, colors)
        if (view is ViewGroup) for (index in 0 until view.childCount) tint(view.getChildAt(index))
    }

    tint(this)
}
