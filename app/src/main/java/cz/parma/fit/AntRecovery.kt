package cz.parma.fit

// The SDK reserves device 0 for "first device in range". Never use it on retry.
internal class AntRecovery {
    private var device: Int? = null
    private var due = Long.MAX_VALUE
    private var attempts = 0
    fun reset() { device = null; attempts = 0; due = Long.MAX_VALUE }
    fun acquired(number: Int, now: Long): Boolean {
        if (number <= 0 || device != null && device != number) return false
        device = number
        due = now + 12000
        return true
    }
    fun measured(at: Long) {
        if (device == null) return
        attempts = 0
        due = at + 12000
    }
    fun lost(now: Long) {
        if (device != null) due = minOf(due, now + 3000)
    }
    // A negative result ends the search. Service ticks stop on pause or completion.
    fun next(now: Long): Int? {
        val number = device ?: return null
        if (now < due) return null
        if (attempts >= 3) { reset(); return -1 }
        due = now + 15000L * ++attempts
        return number
    }
}

internal fun antCheck(radio: Boolean, plugin: Boolean, live: Boolean, state: String): String {
    val missing = listOfNotNull("ANT Radio Service".takeUnless { radio },
        "ANT+ Plugins Service".takeUnless { plugin })
    return when {
        missing.isNotEmpty() -> "Chybí nebo je vypnuto: " + missing.joinToString()
        live -> "ANT+ • přijímač i vysílání potvrzeny živým tepem"
        else -> "Služby ANT+ aktivní • $state. Přijímač a vysílání ověří připojení."
    }
}
