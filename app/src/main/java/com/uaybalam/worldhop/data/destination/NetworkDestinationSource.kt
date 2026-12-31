package com.uaybalam.worldhop.data.destination

import com.uaybalam.worldhop.core.destination.About
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.math.LatLon

class NetworkDestinationSource(
    private val wikivoyage: WikivoyageSource,
    private val serpApi: SerpApiPlacesSource?,
) : DestinationSource {
    override val name = "network"
    override val cached = true
    override val placesOn: Boolean get() = serpApi != null

    override fun about(iata: String, language: String, titles: List<String>): DestinationResponse<About?> =
        wikivoyage.about(language, titles)

    override fun places(iata: String, airport: LatLon, query: String, language: String): DestinationResponse<List<Place>> =
        serpApi?.places(airport, query, language) ?: DestinationResponse.Failed(DestinationFailure.UNAUTHORIZED, NO_KEY)

    private companion object {
        const val NO_KEY = "no_key"
    }
}
