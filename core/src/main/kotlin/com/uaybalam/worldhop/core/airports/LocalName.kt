package com.uaybalam.worldhop.core.airports

data class LocalName(val city: String, val name: String, val aliases: List<String> = emptyList()) {
    val displayCity: String get() = city.ifBlank { name }
}

object AirportNamesCodec {
    val HEADER = listOf("iata", "city", "name", "aliases")

    const val ALIAS_SEPARATOR = '|'

    private val IATA = Regex("^[A-Z]{3}$")

    class Decoded(val names: Map<String, LocalName>, val skipped: Int)

    fun decode(text: String): Decoded? {
        val lines = text.split('\n')
        if (lines.first().split('\t') != HEADER) return null
        val names = LinkedHashMap<String, LocalName>(lines.size * 2)
        var skipped = 0
        for (i in 1 until lines.size) {
            if (i == lines.lastIndex && lines[i].isEmpty()) break
            val c = lines[i].split('\t')
            val valid = c.size == HEADER.size && IATA.matches(c[0]) && c[2].isNotBlank() && c[0] !in names
            if (!valid) {
                skipped++
                continue
            }
            val aliases = c[3].split(ALIAS_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
            names[c[0]] = LocalName(city = c[1].trim(), name = c[2].trim(), aliases = aliases)
        }
        return Decoded(names, skipped)
    }

    fun apply(index: AirportIndex, names: Map<String, LocalName>): AirportIndex =
        if (names.isEmpty()) index else AirportIndex(index.airports.map { it.copy(local = names[it.iata]) })
}
