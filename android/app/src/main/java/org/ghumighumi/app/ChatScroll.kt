package org.ghumighumi.app

/** Follow streamed text only when the last item is fully in view. */
internal fun isAtLatest(total: Int, index: Int, offset: Int, size: Int, viewportEnd: Int): Boolean =
    total > 0 && index == total - 1 && offset.toLong() + size <= viewportEnd.toLong() + 4
