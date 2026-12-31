package com.uaybalam.worldhop.core.config

import com.uaybalam.worldhop.core.destination.CategoryRule

object DestinationConfig {
    const val PLACES_ENGINE = "google_maps"
    const val PLACES_SEARCH_TYPE = "search"

    const val PLACES_ZOOM = 11

    const val PLACES_QUERY = "Things to do"
    const val PLACES_LANGUAGE = "en"

    const val PLACES_MAX = 12
    const val PLACES_MAX_KM = 60.0

    const val DESTINATION_TTL_DAYS = 30L
    const val DESTINATION_DIR = "destinations"

    val WIKIVOYAGE_LANGUAGES = setOf("en", "es", "de", "fr", "it", "pt", "nl", "pl", "ru", "zh", "ja", "sv", "fi")
    const val WIKIVOYAGE_FALLBACK = "en"

    val WIKIVOYAGE_VARIANTS = mapOf("zh" to "zh-cn")

    const val WIKIVOYAGE_HOST_SUFFIX = ".wikivoyage.org"
    const val WIKIVOYAGE_SUMMARY_PATH = "/api/rest_v1/page/summary/"

    const val USER_AGENT_FORMAT = "GlobeHop/%s (+https://github.com/UayBalam-Studios)"

    val PHOTO_HOSTS =
        setOf(
            "serpapi.com",
            "lh3.googleusercontent.com",
            "encrypted-tbn0.gstatic.com",
            "encrypted-tbn1.gstatic.com",
            "encrypted-tbn2.gstatic.com",
            "encrypted-tbn3.gstatic.com",
        )

    const val PHOTO_MAX_BYTES = 524_288

    const val PHOTO_MAX_PX = 480
    const val PHOTO_MEMORY_ENTRIES = 24
    const val PHOTO_DIR = "place_photos"

    val FOOD =
        CategoryRule(
            ids =
                listOf(
                    "restaurant", "cafe", "coffee", "bakery", "brewery", "brewpub", "winery", "food", "pizza", "taqueria",
                    "bistro", "ice_cream", "dessert", "chocolate", "juice", "tea_house", "farmers_market",
                ),
            tokens = listOf("grill", "deli", "diner"),
        )
    val MUSEUMS = CategoryRule(ids = listOf("museum", "gallery", "planetarium", "exhibit"))
    val LANDMARKS =
        CategoryRule(
            ids =
                listOf(
                    "landmark", "monument", "memorial", "historic", "heritage", "castle", "fortress", "palace", "ruins",
                    "archaeolog", "church", "cathedral", "basilica", "chapel", "temple", "mosque", "synagogue", "shrine",
                    "monastery", "abbey", "plaza", "observation_deck", "scenic", "vista", "lookout", "viewpoint",
                    "lighthouse", "statue", "obelisk",
                ),
            tokens = listOf("fort", "tower", "bridge", "mission", "square", "convent"),
            excludes = listOf("museum"),
        )
    val PARKS =
        CategoryRule(
            ids =
                listOf(
                    "nature", "hiking", "botanical", "arboretum", "wildlife", "forest", "waterfall", "canyon", "volcano",
                    "lagoon", "cave", "preserve", "reserve",
                ),
            tokens = listOf("park", "garden", "lake", "trail", "mountain"),
            excludes =
                listOf(
                    "amusement", "theme_park", "water_park", "car_park", "rv_park", "business_park", "industrial", "skate",
                    "trailer", "park_and_ride", "beer_garden", "garden_center",
                ),
        )
    val BEACHES = CategoryRule(ids = listOf("beach"))
    val TOURS = CategoryRule(ids = listOf("tour_agency", "tour_operator", "excursion"))
    val SHOPPING =
        CategoryRule(
            ids = listOf("shopping", "supermarket", "souvenir", "gift_shop", "boutique", "store", "outlet", "handicraft", "bazaar"),
            tokens = listOf("market", "mall"),
            excludes = listOf("hotel"),
        )
    val NIGHTLIFE =
        CategoryRule(
            ids =
                listOf(
                    "night_club", "nightclub", "live_music", "cocktail", "karaoke", "casino", "jazz_club", "comedy_club",
                    "dance_club", "beer_garden", "beer_hall",
                ),
            tokens = listOf("bar", "pub", "lounge", "tavern", "cantina"),
            excludes = listOf("juice", "snack", "salad", "sushi", "coffee", "espresso"),
        )
    val ENTERTAINMENT =
        CategoryRule(
            ids =
                listOf(
                    "zoo", "aquarium", "amusement", "theme_park", "water_park", "theater", "theatre", "cinema", "stadium",
                    "arena", "bowling", "escape_room", "go_kart", "mini_golf", "miniature_golf",
                ),
            excludes = listOf("supplier"),
        )
    val HOTELS =
        CategoryRule(
            ids = listOf("hotel", "resort", "hostel", "motel", "bed_and_breakfast", "guest_house", "lodging"),
            tokens = listOf("inn", "lodge"),
        )
    val TRANSIT =
        CategoryRule(
            ids =
                listOf(
                    "train_station", "railway_station", "bus_station", "bus_terminal", "transit_station", "subway_station",
                    "metro_station", "light_rail", "tramway", "ferry", "cable_car", "funicular",
                ),
            tokens = listOf("tram"),
        )
}
