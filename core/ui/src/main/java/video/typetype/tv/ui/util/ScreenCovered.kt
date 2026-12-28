package video.typetype.tv.ui.util

import androidx.compose.runtime.compositionLocalOf

// True while the startup intro, or for the app a screen opened over it, hides what is below. Previews wait for it to
// end, and so do the screens that put the focus on a text field: it opens the keyboard, which would cover the intro.
val LocalScreenCovered = compositionLocalOf { false }
