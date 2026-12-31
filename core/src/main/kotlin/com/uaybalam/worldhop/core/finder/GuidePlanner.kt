package com.uaybalam.worldhop.core.finder

import com.uaybalam.worldhop.core.config.FinderConfig
import com.uaybalam.worldhop.core.config.ItineraryConfig
import com.uaybalam.worldhop.core.itinerary.ItinerarySchema
import com.uaybalam.worldhop.core.itinerary.Meal
import com.uaybalam.worldhop.core.itinerary.TimeOfDay
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.LocalDate

object GuidePlanner {
    enum class Part(val slots: Set<TimeOfDay>) {
        MORNING(setOf(TimeOfDay.EARLY_MORNING, TimeOfDay.MORNING, TimeOfDay.LATE_MORNING)),
        AFTERNOON(setOf(TimeOfDay.MIDDAY, TimeOfDay.AFTERNOON)),
        EVENING(setOf(TimeOfDay.EVENING, TimeOfDay.NIGHT)),
        ;

        companion object {
            fun of(slot: TimeOfDay): Part = entries.first { slot in it.slots }
        }
    }

    data class Stop(val slot: TimeOfDay, val title: String, val note: String?, val meal: Meal? = null)

    internal enum class Kind { ARRIVAL, FULL, DAY_TRIP, TRIP_HOME, SAME_DAY }

    internal enum class Item(val latest: TimeOfDay, val part: Part? = null, val meal: Meal? = null) {
        CHECK_IN(TimeOfDay.NIGHT),
        BREAKFAST(TimeOfDay.MORNING, meal = Meal.BREAKFAST),
        MORNING_SIGHT(TimeOfDay.LATE_MORNING, part = Part.MORNING),
        LUNCH(TimeOfDay.MIDDAY, meal = Meal.LUNCH),
        AFTERNOON_SIGHT(TimeOfDay.AFTERNOON, part = Part.AFTERNOON),
        EVENING_SIGHT(TimeOfDay.NIGHT, part = Part.EVENING),
        DINNER(TimeOfDay.EVENING, meal = Meal.DINNER),
        CHECK_OUT(TimeOfDay.LATE_MORNING),
        ;

        companion object {
            fun sight(part: Part): Item = entries.first { it.part == part }
        }
    }

    internal data class Frame(val kind: Kind, val from: TimeOfDay?, val items: List<Item>)

    private val ARRIVAL_PRIORITY =
        listOf(Item.CHECK_IN, Item.DINNER, Item.AFTERNOON_SIGHT, Item.LUNCH, Item.EVENING_SIGHT, Item.BREAKFAST, Item.MORNING_SIGHT)
    private val FULL_ITEMS = listOf(Item.BREAKFAST, Item.MORNING_SIGHT, Item.LUNCH, Item.AFTERNOON_SIGHT, Item.DINNER)
    private val TRIP_HOME_ITEMS = listOf(Item.BREAKFAST, Item.MORNING_SIGHT, Item.CHECK_OUT)
    private val DAY_TRIP_ITEMS = listOf(Item.BREAKFAST, Item.MORNING_SIGHT, Item.LUNCH, Item.DINNER)
    private val SAME_DAY_ITEMS = listOf(Item.LUNCH, Item.AFTERNOON_SIGHT)

    internal fun frames(days: Int, departureDay: Int?, landing: TimeOfDay?): List<Frame> =
        (1..days).map { number ->
            val pinned = (if (number == 1 && landing != null) 1 else 0) + (if (number == departureDay) 1 else 0)
            val cap = ItineraryConfig.MAX_STOPS_PER_DAY - pinned
            when {
                number == 1 -> {
                    val from = landing ?: FinderConfig.DAY_ONE_FROM
                    when {
                        number == departureDay -> Frame(Kind.SAME_DAY, from, SAME_DAY_ITEMS.filter { it.latest >= from }.take(cap))
                        from == TimeOfDay.NIGHT -> Frame(Kind.ARRIVAL, from, listOf(Item.CHECK_IN))
                        else -> {
                            val kept = ARRIVAL_PRIORITY.filter { it.latest >= from }.take(minOf(cap, FinderConfig.DAY_ONE_STOPS))
                            Frame(Kind.ARRIVAL, from, kept.sorted())
                        }
                    }
                }
                number == departureDay -> Frame(Kind.TRIP_HOME, null, TRIP_HOME_ITEMS.take(cap))
                else -> Frame(Kind.FULL, null, FULL_ITEMS.take(cap))
            }
        }

    fun days(
        city: String,
        ideas: List<Idea>,
        start: LocalDate,
        days: Int,
        departureDay: Int?,
        landing: TimeOfDay?,
        seed: Int,
        lines: GuideLines = GuideLines.EN,
    ): List<List<Stop>> {
        val dates = (0 until days).map { start.plusDays(it.toLong()) }
        val tripMonths = dates.map { it.month }.toSet()

        fun ordered(items: List<Idea>): List<Idea> {
            val seasonal = items.filter { idea -> idea.months != null && tripMonths.any(idea::inSeason) }
            return seasonal + rotated(items.filter { it.months == null }, seed)
        }

        val sights = ideas.filter { it.meal == null }
        val labels = ideas.mapNotNull { idea -> idea.area?.let { it to (idea.shownArea ?: it) } }.toMap()
        val pools = Part.entries.associateWith { part -> ordered(sights.filter { !it.dayTrip && Part.of(it.slot) == part }) }
        val anywhere = Meal.entries.associateWith { meal -> ordered(ideas.filter { it.meal == meal && it.area == null }) }
        val byArea =
            Meal.entries.associateWith { meal ->
                ideas.filter { it.meal == meal && it.area != null }.groupBy { it.area!! }.mapValues { (_, picks) -> ordered(picks) }
            }

        val frames = frames(days, departureDay, landing).toMutableList()
        val trips = assignDayTrips(frames, dates, ordered(sights.filter { it.dayTrip }))
        val wanted = frames.map { frame -> if (frame.kind == Kind.DAY_TRIP) emptyList() else frame.items.mapNotNull { it.part } }
        val parts = layout(wanted, pools.mapValues { it.value.size }).map { it.toMutableSet() }
        fillWithEvenings(frames, parts, pools.getValue(Part.EVENING).size - parts.count { Part.EVENING in it })

        val used = HashSet<Idea>()
        return frames.mapIndexed { index, frame ->
            val date = dates[index]
            val from = frame.from.takeIf { index == 0 }
            val chosen = LinkedHashMap<Item, Idea>()
            trips[index]?.let { chosen[Item.MORNING_SIGHT] = it }
            var anchor: String? = null
            for (part in Part.entries) {
                if (part !in parts[index]) continue
                val fits = { idea: Idea -> idea !in used && idea.inSeason(date.month) && (from == null || idea.slot >= from) }
                val pool = pools.getValue(part)
                val idea =
                    (if (anchor != null) pool.firstOrNull { fits(it) && (it.months != null || it.area == anchor) } else null)
                        ?: pool.firstOrNull(fits)
                        ?: continue
                used += idea
                chosen[Item.sight(part)] = idea
                if (anchor == null) anchor = idea.area
            }
            val stops = ArrayList<Pair<Item, Stop>>()
            for (item in frame.items + chosen.keys.filter { it !in frame.items }) {
                val stop =
                    when (item) {
                        Item.CHECK_IN -> Stop(frame.from ?: FinderConfig.DAY_ONE_FROM, lines.checkIn, null)
                        Item.CHECK_OUT -> Stop(FinderConfig.CHECK_OUT_AT, lines.checkOut, lines.checkOutNote)
                        Item.BREAKFAST, Item.LUNCH, Item.DINNER -> {
                            val meal = item.meal!!
                            val area = mealArea(meal, frame.kind, chosen)
                            val fits = { pick: Idea -> pick !in used && pick.inSeason(date.month) }
                            val inTown = frame.kind == Kind.DAY_TRIP && meal == Meal.LUNCH
                            val pick =
                                area?.let { byArea.getValue(meal)[it] }?.firstOrNull(fits)
                                    ?: if (inTown) null else anywhere.getValue(meal).firstOrNull(fits)
                            if (pick != null) {
                                used += pick
                                Stop(meal.slot, pick.title, pick.note, meal)
                            } else {
                                Stop(meal.slot, fallback(meal, area?.let { labels[it] ?: it }, city, lines), null, meal)
                            }
                        }
                        else -> chosen[item]?.let { Stop(it.slot, it.title, it.note) }
                    } ?: continue
                stops += item to stop
            }
            if (frame.kind == Kind.FULL && chosen.isEmpty()) stops += Item.MORNING_SIGHT to Stop(TimeOfDay.MORNING, lines.freeDay.format(city), null)
            stops.sortedBy { it.first }.map { it.second }.sortedBy { it.slot }
        }
    }

    private fun mealArea(meal: Meal, kind: Kind, chosen: Map<Item, Idea>): String? {
        val morning = chosen[Item.MORNING_SIGHT]?.area
        val afternoon = chosen[Item.AFTERNOON_SIGHT]?.area
        val evening = chosen[Item.EVENING_SIGHT]?.area
        return when (meal) {
            Meal.BREAKFAST -> if (kind == Kind.DAY_TRIP) null else morning
            Meal.LUNCH -> morning ?: afternoon
            Meal.DINNER -> if (kind == Kind.DAY_TRIP) evening else evening ?: afternoon ?: morning
        }
    }

    private fun fallback(meal: Meal, area: String?, city: String, lines: GuideLines): String =
        when (meal) {
            Meal.BREAKFAST -> lines.breakfastAnywhere
            Meal.LUNCH -> area?.let { lines.lunchIn.format(it) } ?: lines.lunchAnywhere
            Meal.DINNER -> lines.dinnerIn.format(area ?: city)
        }

    private fun assignDayTrips(frames: MutableList<Frame>, dates: List<LocalDate>, trips: List<Idea>): Map<Int, Idea> {
        val full = frames.indices.filter { frames[it].kind == Kind.FULL }
        if (full.size < FinderConfig.DAY_TRIP_FROM_FULL_DAYS || trips.isEmpty()) return emptyMap()
        val count = minOf((full.size + FinderConfig.FULL_DAYS_PER_DAY_TRIP - 1) / FinderConfig.FULL_DAYS_PER_DAY_TRIP, trips.size)
        val assigned = LinkedHashMap<Int, Idea>()
        for (i in 0 until count) {
            val day = full[(i + 1) * full.size / (count + 1)]
            val trip = trips.firstOrNull { it !in assigned.values && it.inSeason(dates[day].month) } ?: continue
            assigned[day] = trip
            frames[day] = Frame(Kind.DAY_TRIP, null, DAY_TRIP_ITEMS)
        }
        return assigned
    }

    private fun fillWithEvenings(frames: List<Frame>, parts: List<MutableSet<Part>>, left: Int) {
        var remaining = left
        val short = frames.indices.filter { frames[it].kind == Kind.FULL && parts[it].size < FULL_DAY_SIGHTS }.sortedBy { parts[it].size }
        for (day in short) {
            if (remaining <= 0) return
            if (parts[day].add(Part.EVENING)) remaining--
        }
    }

    private fun layout(wanted: List<List<Part>>, supply: Map<Part, Int>): List<Set<Part>> {
        val left = supply.toMutableMap()
        val taken = List(wanted.size) { mutableSetOf<Part>() }
        val order = wanted.indices.sortedBy { wanted[it].size }
        fun share(part: Part): Double = left.getValue(part).toDouble() / wanted.indices.count { part in wanted[it] && part !in taken[it] }
        repeat(Part.entries.size) {
            for (day in order) {
                val part = wanted[day].filter { it !in taken[day] && left.getValue(it) > 0 }.maxByOrNull(::share) ?: continue
                taken[day] += part
                left[part] = left.getValue(part) - 1
            }
        }
        return taken
    }

    fun json(days: List<List<Stop>>): String =
        buildJsonObject {
            putJsonArray(ItinerarySchema.DAYS) {
                for (stops in days) {
                    addJsonObject {
                        putJsonArray(ItinerarySchema.STOPS) {
                            for (stop in stops) {
                                addJsonObject {
                                    put(ItinerarySchema.TIME_OF_DAY, stop.slot.code)
                                    put(ItinerarySchema.TITLE, stop.title)
                                    stop.note?.let { put(ItinerarySchema.NOTE, it) }
                                    stop.meal?.let { put(ItinerarySchema.MEAL, it.code) }
                                }
                            }
                        }
                    }
                }
            }
        }.toString()

    private fun <T> rotated(items: List<T>, seed: Int): List<T> {
        if (items.isEmpty()) return items
        val shift = Math.floorMod(seed, items.size)
        return items.drop(shift) + items.take(shift)
    }

    private const val FULL_DAY_SIGHTS = 2

    const val FREE_DAY = "Free day to explore %s"

    const val CHECK_IN = "Check in and settle"

    const val CHECK_OUT = "Check out"
    const val CHECK_OUT_NOTE = "Ask to store your bags"

    const val BREAKFAST_ANYWHERE = "A café near where you stay"
    const val LUNCH_IN = "A bite in %s"
    const val LUNCH_ANYWHERE = "A bite nearby"
    const val DINNER_IN = "A table in %s"
}

data class GuideLines(
    val freeDay: String = GuidePlanner.FREE_DAY,
    val checkIn: String = GuidePlanner.CHECK_IN,
    val checkOut: String = GuidePlanner.CHECK_OUT,
    val checkOutNote: String = GuidePlanner.CHECK_OUT_NOTE,
    val breakfastAnywhere: String = GuidePlanner.BREAKFAST_ANYWHERE,
    val lunchIn: String = GuidePlanner.LUNCH_IN,
    val lunchAnywhere: String = GuidePlanner.LUNCH_ANYWHERE,
    val dinnerIn: String = GuidePlanner.DINNER_IN,
) {
    val all: List<String> get() = listOf(freeDay, checkIn, checkOut, checkOutNote, breakfastAnywhere, lunchIn, lunchAnywhere, dinnerIn)

    companion object {
        val EN = GuideLines()
    }
}
