package org.ghumighumi.app

import kotlin.math.abs

/** Return a supported near-60 Hz rate, or 0 so Android chooses the display mode. */
internal fun preferredSixtyHz(rates: Iterable<Float>): Float = rates
    .filter { it.isFinite() && it > 0f && abs(it - 60f) <= 0.5f }
    .minByOrNull { abs(it - 60f) } ?: 0f
