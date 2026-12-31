package com.uaybalam.worldhop.core.airports

import com.uaybalam.worldhop.core.config.SearchConfig
import com.uaybalam.worldhop.core.l10n.CountryNames
import com.uaybalam.worldhop.core.l10n.TextColumns
import java.text.Normalizer
import java.util.Locale

data class Suggestion(val airport: Airport, val score: Int)

class AirportSearch(index: AirportIndex) {
    private class Entry(
        val airport: Airport,
        val city: String,
        val name: String,
        val nameWords: List<String>,
        val country: String,
        val zhCity: String?,
        val zhAliases: List<String>,
        val zhName: String?,
        val zhCountry: String?,
    )

    private val entries =
        index.airports.map { airport ->
            val name = TextNorm.normalize(airport.name)
            val local = airport.local
            Entry(
                airport = airport,
                city = TextNorm.normalize(airport.city),
                name = name,
                nameWords = name.split(' ').filter { it.isNotEmpty() },
                country = TextNorm.normalize(airport.countryName),
                zhCity = local?.displayCity?.let(TextNorm::compact)?.takeIf { it.isNotEmpty() },
                zhAliases = local?.aliases.orEmpty().map(TextNorm::compact).filter { it.isNotEmpty() },
                zhName = local?.name?.let(TextNorm::compact)?.takeIf { it.isNotEmpty() },
                zhCountry = CountryNames.zh(airport.countryCode)?.let(TextNorm::compact),
            )
        }

    fun search(raw: String, max: Int = SearchConfig.MAX_SUGGESTIONS): List<Suggestion> {
        if (TextColumns.hasHan(raw)) return searchHan(raw, max)
        val qn = TextNorm.normalize(raw)
        val qu = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim().uppercase(Locale.ROOT)
        if (qn.isEmpty() && qu.isEmpty()) return emptyList()
        val letters = qu.all { it in 'A'..'Z' }
        val query =
            Query(
                qn = qn,
                qu = qu,
                exactIata = letters && qu.length == IATA_LENGTH,
                iataPrefix = letters && qu.length in 1 until IATA_LENGTH,
            )
        val scored = ArrayList<Pair<Entry, Int>>()
        for (entry in entries) {
            score(entry, query)?.let { scored += entry to it }
        }
        return scored
            .sortedWith(RANKING)
            .take(max)
            .map { (entry, score) -> Suggestion(entry.airport, score) }
    }

    private fun searchHan(raw: String, max: Int): List<Suggestion> {
        val q = TextNorm.compact(raw)
        if (q.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<Entry, Int>>()
        for (entry in entries) {
            hanScore(entry, q)?.let { scored += entry to it }
        }
        return scored
            .sortedWith(HAN_RANKING)
            .take(max)
            .map { (entry, score) -> Suggestion(entry.airport, score) }
    }

    private fun hanScore(e: Entry, q: String): Int? =
        when {
            e.zhCity == q -> SCORE_HAN_CITY
            q in e.zhAliases -> SCORE_HAN_ALIAS
            e.zhCity?.startsWith(q) == true || e.zhAliases.any { it.startsWith(q) } -> SCORE_HAN_CITY_PREFIX
            e.zhName?.startsWith(q) == true -> SCORE_HAN_NAME
            e.zhCountry?.startsWith(q) == true -> SCORE_HAN_COUNTRY
            q.length >= SearchConfig.MIN_HAN_SUBSTRING && (e.zhName?.contains(q) == true || e.zhCity?.contains(q) == true) -> SCORE_HAN_SUBSTRING
            else -> null
        }

    private class Query(val qn: String, val qu: String, val exactIata: Boolean, val iataPrefix: Boolean)

    private fun score(e: Entry, q: Query): Int? =
        when {
            q.exactIata && e.airport.iata == q.qu -> SCORE_IATA
            q.iataPrefix && e.airport.iata.startsWith(q.qu) -> SCORE_IATA_PREFIX
            q.qn.length >= 2 && e.city.startsWith(q.qn) -> SCORE_CITY
            q.qn.length >= 2 && (e.name.startsWith(q.qn) || e.nameWords.any { it.startsWith(q.qn) }) -> SCORE_NAME
            q.qn.length >= MIN_COUNTRY_CHARS && e.country.startsWith(q.qn) -> SCORE_COUNTRY
            q.qn.length >= MIN_COUNTRY_CHARS && (e.name.contains(q.qn) || e.city.contains(q.qn)) -> SCORE_SUBSTRING
            else -> null
        }

    companion object {
        fun keyPick(found: List<Suggestion>): Airport? {
            val top = found.firstOrNull() ?: return null
            return top.airport.takeIf { top.score == SCORE_IATA || found.size == 1 }
        }

        private val RANKING: Comparator<Pair<Entry, Int>> =
            compareBy({ it.second }, { it.first.airport.tier.number }, { it.first.city }, { it.first.airport.iata })

        private val HAN_RANKING: Comparator<Pair<Entry, Int>> =
            compareBy(
                { it.second },
                { it.first.airport.tier.number },
                { it.first.zhCity?.length ?: Int.MAX_VALUE },
                { it.first.airport.iata },
            )

        const val SCORE_IATA = 0
        const val SCORE_IATA_PREFIX = 1
        const val SCORE_CITY = 2
        const val SCORE_NAME = 3
        const val SCORE_COUNTRY = 4
        const val SCORE_SUBSTRING = 5

        const val SCORE_HAN_CITY = 2
        const val SCORE_HAN_ALIAS = 3
        const val SCORE_HAN_CITY_PREFIX = 4
        const val SCORE_HAN_NAME = 5
        const val SCORE_HAN_COUNTRY = 6
        const val SCORE_HAN_SUBSTRING = 7
        private const val IATA_LENGTH = 3
        private const val MIN_COUNTRY_CHARS = 3
    }
}
