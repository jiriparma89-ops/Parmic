package cz.parma.fit

// Never silently return partial data for workout matching or pulse statistics.
internal suspend fun <T> healthPages(read: suspend (String?) -> Pair<List<T>, String?>): List<T> {
    val result = mutableListOf<T>()
    val seen = mutableSetOf<String>()
    var token: String? = null
    do {
        val (records, next) = read(token)
        result.addAll(records)
        token = next?.takeIf { it.isNotBlank() }
        check(token == null || seen.add(token)) { "Opakovaná stránka Health Connect" }
    } while (token != null)
    return result
}
