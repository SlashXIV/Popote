package com.gabrielifrim.popote.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gabrielifrim.popote.R

/** « 45 min », « 2 h », « 1 h 30 ». */
@Composable
fun durationLabel(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.minutes, minutes)
    minutes % 60 == 0 -> stringResource(R.string.hours, minutes / 60)
    else -> stringResource(R.string.hours_minutes, minutes / 60, minutes % 60)
}

@Composable
fun servingsLabel(count: Int): String = pluralStringResource(R.plurals.servings, count, count)
