package com.uaybalam.worldhop.ui.windows.trips

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.worldhop.R
import com.uaybalam.worldhop.core.airports.Airport
import com.uaybalam.worldhop.core.destination.Place
import com.uaybalam.worldhop.core.math.DistanceUnit
import com.uaybalam.worldhop.core.math.Geo
import com.uaybalam.worldhop.core.math.LatLon
import com.uaybalam.worldhop.data.destination.PhotoLoader
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun Photo(
    url: String,
    photos: PhotoLoader,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholder: Boolean = true,
) {
    val photo = remember(url, photos) { mutableStateOf(photos.cached(url)) }
    LaunchedEffect(url, photos) { if (photo.value == null) photo.value = photos.load(url) }
    val bitmap = photo.value
    Box(modifier = if (placeholder) modifier.background(PicoTheme.colorScheme.fillSecondary) else modifier) {
        bitmap?.let {
            Image(bitmap = it, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = contentScale)
        }
    }
}

@Composable
internal fun Notice(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = PicoTheme.typography.bodyLarge, color = PicoTheme.colorScheme.labelSecondary, modifier = modifier)
}

@Composable
internal fun placeDistance(place: Place, airport: Airport?, units: DistanceUnit, locale: Locale): String? {
    val location = place.location ?: return null
    val from = airport ?: return null
    return distanceText(Geo.distanceKm(LatLon(from.lat, from.lon), location), units, locale)
}

@Composable
internal fun distanceText(km: Double, units: DistanceUnit, locale: Locale): String =
    stringResource(if (units == DistanceUnit.MI) R.string.mi else R.string.km, Geo.formatNumber(km, units, locale))

@Composable
internal fun listSeparator(): String = stringResource(R.string.list_separator)

@Composable
internal fun dotSeparator(): String = stringResource(R.string.dot_separator)

@Composable
internal fun joinMeta(first: String?, second: String?): String =
    if (first != null && second != null) stringResource(R.string.place_meta, first, second) else first ?: second.orEmpty()

@Composable
internal fun rememberDatePattern(locale: Locale, skeleton: String): DateTimeFormatter =
    remember(locale, skeleton) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale) }

internal const val PATTERN_DAY = "EEEMMMd"
internal const val PATTERN_SHORT_DAY = "MMMd"

internal const val PATTERN_DATE = "d"
