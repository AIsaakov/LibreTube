package com.github.libretube.ui.views

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.preference.Preference
import com.github.libretube.R
import com.github.libretube.databinding.DialogSliderBinding
import com.github.libretube.helpers.PreferenceHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.roundToInt

/**
 * Chooses how far volume normalization turns quiet videos up at most, with a slider from 0 dB
 * to [MAX_BOOST_DB] in 1 dB steps and one more position past the end for no limit.
 *
 * The value is stored as a string, a number of dB or empty for no limit, which is how
 * `PlayerHelper.loudnessMaxBoostDb` reads it.
 */
class LoudnessBoostPreference(
    context: Context,
    attributeSet: AttributeSet
) : Preference(context, attributeSet) {
    private var position: Int
        get() = toPosition(PreferenceHelper.getString(key, ""))
        set(value) = PreferenceHelper.putString(key, toStoredValue(value))

    override fun getSummary(): CharSequence = label(position)

    override fun onClick() {
        val binding = DialogSliderBinding.inflate(LayoutInflater.from(context))

        fun updateButtons() {
            binding.minus.alpha = if (binding.slider.value == 0f) 0.5f else 1f
            binding.plus.alpha = if (binding.slider.value == NO_LIMIT_POSITION.toFloat()) 0.5f else 1f
            binding.currentValue.text = label(binding.slider.value.roundToInt())
        }

        binding.slider.apply {
            valueFrom = 0f
            valueTo = NO_LIMIT_POSITION.toFloat()
            stepSize = 1f
            value = position.toFloat()
            setLabelFormatter { label(it.roundToInt()) }
            addOnChangeListener { _, _, _ -> updateButtons() }
        }
        binding.minus.setOnClickListener {
            binding.slider.value = maxOf(0f, binding.slider.value - 1)
        }
        binding.plus.setOnClickListener {
            binding.slider.value = minOf(NO_LIMIT_POSITION.toFloat(), binding.slider.value + 1)
        }
        updateButtons()

        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(binding.root)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.okay) { _, _ ->
                position = binding.slider.value.roundToInt()
                notifyChanged()
            }
            .show()
    }

    private fun label(position: Int): String =
        if (position == NO_LIMIT_POSITION) {
            context.getString(R.string.no_limit)
        } else {
            context.getString(R.string.loudness_boost_db, position)
        }

    companion object {
        const val MAX_BOOST_DB = 20

        /** The slider position past [MAX_BOOST_DB] that stands for no limit. */
        const val NO_LIMIT_POSITION = MAX_BOOST_DB + 1

        /** The slider position for a stored value, which is a number of dB or empty for no limit. */
        fun toPosition(storedValue: String): Int =
            storedValue.toFloatOrNull()?.roundToInt()?.coerceIn(0, MAX_BOOST_DB) ?: NO_LIMIT_POSITION

        fun toStoredValue(position: Int): String =
            if (position >= NO_LIMIT_POSITION) "" else position.coerceAtLeast(0).toString()
    }
}
