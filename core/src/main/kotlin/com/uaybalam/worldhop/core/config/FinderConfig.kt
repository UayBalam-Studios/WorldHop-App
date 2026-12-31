package com.uaybalam.worldhop.core.config

import com.uaybalam.worldhop.core.itinerary.TimeOfDay

object FinderConfig {
    const val DIR = "finder"
    const val FILE = "places.json"

    const val ZH_FILE = "places.zh-Hans.json"
    const val IDEAS_ZH_FILE = "ideas.zh-Hans.json"
    const val VERSION = 1

    val ID = LandmarkConfig.ID
    val IATA = LandmarkConfig.IATA

    const val MAX_PLACES = 120

    const val MAX_NAME = 32
    const val MAX_COUNTRY = 32
    const val MAX_PITCH = 90
    const val MAX_PEAK_WHAT = 40
    const val MAX_PEAKS = 3

    const val MAX_SCORE = 3
    const val MONTHS = 12

    const val SNOW_SEASON_FROM = 2

    const val MIN_HIGH_C = -30.0
    const val MAX_HIGH_C = 50.0
    const val WARM_FROM_C = 25.0
    const val MILD_FROM_C = 16.0

    const val WEIGHT_STYLE = 0.35
    const val WEIGHT_SEASON = 0.30
    const val WEIGHT_WEATHER = 0.15
    const val WEIGHT_COMPANY = 0.10
    const val WEIGHT_LENGTH = 0.10

    const val CRUISE_KMH = 800.0
    const val GROUND_HOURS = 0.5

    const val MIN_TRIP_KM = 300.0

    const val SHORT_HOURS = 4.0
    const val MID_HOURS = 8.0
    const val WIDE_HOURS = 12.0
    const val RELAX_STEP_H = 2.0

    const val NEUTRAL_SHARE = 0.5
    const val STYLE_BEST_SHARE = 0.5

    const val WEATHER_NEAR_SHARE = 0.4

    const val LONG_WEEKEND_FULL_H = 4.0
    const val LONG_WEEKEND_NONE_H = 10.0
    const val WEEK_FULL_H = 12.0
    const val WEEK_NONE_H = 20.0

    const val PICKS = 3

    const val CLOSER_SHARE = 0.6

    const val LEAD_DAYS = 14L
    const val DATE_OPTIONS = 2

    const val HOME_SUGGESTIONS = 2
    const val HOME_NEAR_KM = 300.0

    const val FROM_MATCHES = 3

    const val IDEAS_FILE = "ideas.json"
    const val IDEAS_VERSION = 2
    const val MIN_SIGHTS = 10
    const val MAX_SIGHTS = 20
    const val MAX_DAY_TRIPS = 2
    const val MIN_MEALS = 4
    const val MAX_MEALS = 8
    const val MIN_ANYWHERE_MEALS = 3
    const val MIN_AREAS = 2
    const val MAX_AREAS = 10
    const val MAX_AREA = 24
    const val GUIDE_MODEL = "chupi-guide"

    const val MIN_MORNING_SIGHTS = 4
    const val MIN_AFTERNOON_SIGHTS = 4
    const val MIN_AT_AFTERNOON = 2
    const val MIN_EVENING_SIGHTS = 2

    val DAY_ONE_FROM = TimeOfDay.AFTERNOON
    const val DAY_ONE_STOPS = 4
    val CHECK_OUT_AT = TimeOfDay.LATE_MORNING
    const val DAY_TRIP_FROM_FULL_DAYS = 2
    const val FULL_DAYS_PER_DAY_TRIP = 3
}
