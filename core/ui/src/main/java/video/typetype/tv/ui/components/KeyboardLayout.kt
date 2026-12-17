package video.typetype.tv.ui.components

import java.util.Locale

// The letters follow the keyboard people of the system language already know; digits sit on top like on a keyboard.
enum class KeyboardLayout(val letterRows: List<String>) {
    Qwerty(listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")),
    Azerty(listOf("azertyuiop", "qsdfghjklm", "wxcvbn")),
    Qwertz(listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"));

    val rows: List<String> get() = listOf(DIGITS) + letterRows

    companion object {
        const val DIGITS = "1234567890"
        const val WIDEST_ROW = 10

        fun forLocale(locale: Locale): KeyboardLayout {
            val language = locale.language
            val country = locale.country
            return when {
                country == "CH" || language in QWERTZ_LANGUAGES -> Qwertz
                country == "BE" || (language == "fr" && country != "CA") -> Azerty
                else -> Qwerty
            }
        }

        private val QWERTZ_LANGUAGES = setOf("de", "cs", "sk", "hu", "sl", "hr", "bs")
    }
}
