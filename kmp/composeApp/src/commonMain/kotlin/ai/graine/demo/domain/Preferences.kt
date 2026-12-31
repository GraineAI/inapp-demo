package ai.graine.demo.domain

import ai.graine.demo.platform.KeyValueStore

/**
 * Profile → Preferences: when to call the person, and what to call them. Kept on this phone for each use case and
 * person, and sent nowhere. A short form on purpose: the page guide fills it in one go while the person watches.
 */
data class Preferences(val bestTime: String = TIMES.first(), val callMe: String = "") {
    companion object {
        /** The times a person may prefer to be called; the first is the default. */
        val TIMES = listOf("Any time", "Mornings", "Afternoons", "Evenings")

        /** How long the name to be called by may be. */
        const val CALL_ME_MAX = 40

        /** What can be kept: a time this app offers (else the first), and one line of a name. */
        fun clean(bestTime: String?, callMe: String?) = Preferences(
            bestTime = TIMES.firstOrNull { it == bestTime } ?: TIMES.first(),
            callMe = callMe.orEmpty().replace('\n', ' ').trim().take(CALL_ME_MAX).trim(),
        )

        private fun key(packId: String, userId: String) = "demo.preferences.$packId.$userId"

        fun load(store: KeyValueStore, packId: String, userId: String): Preferences {
            val kept = store.getString(key(packId, userId))?.split('\n', limit = 2).orEmpty()
            return clean(kept.getOrNull(0), kept.getOrNull(1))
        }

        fun save(store: KeyValueStore, packId: String, userId: String, preferences: Preferences) =
            store.putString(key(packId, userId), preferences.bestTime + "\n" + preferences.callMe)
    }
}
