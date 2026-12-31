package com.uaybalam.worldhop.core.saved

import com.uaybalam.worldhop.core.config.SavedTripsConfig
import com.uaybalam.worldhop.core.config.TripConfig
import com.uaybalam.worldhop.core.fares.FareDestination
import com.uaybalam.worldhop.core.fares.FareOption
import com.uaybalam.worldhop.core.fares.FareQuery
import com.uaybalam.worldhop.core.fares.FareSegment
import com.uaybalam.worldhop.core.links.LinkQuery
import com.uaybalam.worldhop.core.trip.Decoded
import com.uaybalam.worldhop.core.trip.StoreJson
import com.uaybalam.worldhop.core.trip.TripType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

object SavedTripsCodec {
    fun encode(items: List<SavedTrip>): String =
        StoreJson.format.encodeToString(SavedTripsRecord.serializer(), SavedTripsRecord(trips = items.map(SavedTripRecord::of)))

    fun decode(text: String): Decoded<List<SavedTrip>> =
        StoreJson.decode(text, SavedTripsRecord.serializer()) { record ->
            record.trips.take(SavedTripsConfig.MAX_SAVED_TRIPS).map(SavedTripRecord::toTrip)
        }
}

@Serializable
private data class SavedTripsRecord(val version: Int = StoreJson.VERSION, val trips: List<SavedTripRecord> = emptyList())

@Serializable
private data class SavedTripRecord(
    val id: String,
    val from: String,
    val to: String,
    val tripType: TripType,
    val passengers: Int,
    val departure: String,
    @SerialName("return") val returnDate: String? = null,
    val currency: String,
    val language: String,
    val country: String = "",
    val fare: FareRecord,
    val plan: Boolean = false,
    val savedAtEpochMs: Long,
    val prices: List<PricePointRecord> = emptyList(),
    val lastCheck: PriceCheckRecord? = null,
    val note: String = "",
    val noteEditedEpochMs: Long? = null,
    val destination: DestinationRecord? = null,
) {
    fun toTrip() =
        SavedTrip(
            id = id,
            query =
                FareQuery(
                    link =
                        LinkQuery(
                            from = from,
                            to = to,
                            tripType = tripType,
                            departure = LocalDate.parse(departure),
                            returnDate = returnDate?.takeIf { tripType == TripType.ROUND_TRIP }?.let(LocalDate::parse),
                            passengers = passengers.coerceIn(TripConfig.MIN_PASSENGERS, TripConfig.MAX_PASSENGERS),
                        ),
                    currency = currency,
                    language = language,
                    country = country,
                ),
            fare = if (plan) null else fare.toOption(),
            savedAtEpochMs = savedAtEpochMs,
            prices = prices.map { PricePoint(it.epochMs, it.price) },
            lastCheck = lastCheck?.let { PriceCheck(it.epochMs, it.listed, it.cheapest) },
            note = note,
            noteEditedEpochMs = noteEditedEpochMs,
            destination = destination?.let { FareDestination(it.city, it.country, it.countryCode, it.imageUrl) },
        )

    companion object {
        fun of(trip: SavedTrip): SavedTripRecord {
            val link = trip.query.link
            return SavedTripRecord(
                id = trip.id,
                from = link.from,
                to = link.to,
                tripType = link.tripType,
                passengers = link.passengers,
                departure = link.departure.toString(),
                returnDate = link.returnDate?.toString(),
                currency = trip.query.currency,
                language = trip.query.language,
                country = trip.query.country,
                fare = trip.fare?.let(FareRecord::of) ?: FareRecord.PLAN,
                plan = trip.isPlan,
                savedAtEpochMs = trip.savedAtEpochMs,
                prices = trip.prices.map { PricePointRecord(it.epochMs, it.price) },
                lastCheck = trip.lastCheck?.let { PriceCheckRecord(it.epochMs, it.listed, it.cheapest) },
                note = trip.note,
                noteEditedEpochMs = trip.noteEditedEpochMs,
                destination = trip.destination?.let { DestinationRecord(it.city, it.country, it.countryCode, it.imageUrl) },
            )
        }
    }
}

@Serializable
private data class DestinationRecord(
    val city: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val imageUrl: String? = null,
)

@Serializable
private data class FareRecord(
    val price: Int? = null,
    val minutes: Int,
    val stops: Int,
    val airlines: List<String> = emptyList(),
    val departure: String? = null,
    val arrival: String? = null,
    val logoUrl: String? = null,
    val segments: List<SegmentRecord> = emptyList(),
) {
    fun toOption() =
        FareOption(
            price = price,
            minutes = minutes,
            stops = stops,
            airlines = airlines,
            departure = departure?.let(LocalDateTime::parse),
            arrival = arrival?.let(LocalDateTime::parse),
            segments = segments.map(SegmentRecord::toSegment),
            logoUrl = logoUrl,
        )

    companion object {
        val PLAN = FareRecord(minutes = 0, stops = 0)

        fun of(option: FareOption) =
            FareRecord(
                price = option.price,
                minutes = option.minutes,
                stops = option.stops,
                airlines = option.airlines,
                departure = option.departure?.toString(),
                arrival = option.arrival?.toString(),
                logoUrl = option.logoUrl,
                segments = option.segments.map(SegmentRecord::of),
            )
    }
}

@Serializable
private data class SegmentRecord(
    val from: String? = null,
    val to: String? = null,
    val departure: String? = null,
    val carrier: String? = null,
    val number: String? = null,
) {
    fun toSegment() = FareSegment(from, to, departure?.let(LocalDateTime::parse), carrier, number)

    companion object {
        fun of(segment: FareSegment) =
            SegmentRecord(segment.from, segment.to, segment.departure?.toString(), segment.carrier, segment.number)
    }
}

@Serializable
private data class PricePointRecord(val epochMs: Long, val price: Int)

@Serializable
private data class PriceCheckRecord(val epochMs: Long, val listed: Boolean, val cheapest: Int? = null)
