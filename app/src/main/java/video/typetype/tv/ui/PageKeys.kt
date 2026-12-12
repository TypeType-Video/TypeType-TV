package video.typetype.tv.ui

import android.view.KeyEvent as AndroidKeyEvent

internal val PAGE_DOWN_KEYS = setOf(AndroidKeyEvent.KEYCODE_CHANNEL_DOWN, AndroidKeyEvent.KEYCODE_PAGE_DOWN)
internal val PAGE_KEYS = PAGE_DOWN_KEYS + setOf(AndroidKeyEvent.KEYCODE_CHANNEL_UP, AndroidKeyEvent.KEYCODE_PAGE_UP)

// Channel and page keys skip this many rows at once.
internal const val PAGE_STEPS = 3
