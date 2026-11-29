package org.ghumighumi.app

import java.util.Locale

/** Conservative offline fallback. Never calls a model or treats static data as live. */
internal object ChatRouter {
    enum class Decision { EMERGENCY, CHECK_ONLINE, NO_DATA }
    private val emergency = listOf(
        "accident", "landslide", "injured", "injury", "altitude sickness", "lost",
        "दुर्घटना", "हादसा", "भूस्खलन", "घायल", "रास्ता भटक", "ऊंचाई की बीमारी",
        "durghatna", "hadsa", "bhuskhalaan", "ghayal", "rasta bhatak", "raasta bhatak"
    )
    private val live = listOf(
        "road status", "road condition", "road closed", "opening hours", "opening time", "price", "cost", "fare", "permit", "weather", "forecast",
        "सड़क", "सड़क", "खुलने", "समय", "कीमत", "किराया", "परमिट", "मौसम",
        "sadak", "road khula", "khulne", "keemat", "kiraya", "mausam"
    )
    fun decide(question: String): Decision {
        val text = question.lowercase(Locale.ROOT)
        return when {
            emergency.any(text::contains) -> Decision.EMERGENCY
            live.any(text::contains) -> Decision.CHECK_ONLINE
            else -> Decision.NO_DATA
        }
    }
}
