package com.example.data.repository

import com.example.data.model.CatalogService
import com.example.data.model.ServiceCategory

object CatalogDefaults {
    val defaultServices: List<CatalogService> = listOf(
        CatalogService(
            id = "svc_dom_jnb_cpt",
            category = ServiceCategory.DOMESTIC_FLIGHT.name,
            title = "Johannesburg (JNB) to Cape Town (CPT)",
            subtitle = "Return economy / flexible business concierge fare with checked baggage",
            location = "O.R. Tambo -> Cape Town Int'l",
            providerName = "SA Domestic Air Desk",
            basePriceCents = 345_000L,
            serviceFeeCents = 25_000L,
            unitLabel = "per traveller",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "Economy & Business",
            imageKey = "flight"
        ),
        CatalogService(
            id = "svc_intl_jnb_lhr",
            category = ServiceCategory.INTERNATIONAL_FLIGHT.name,
            title = "Johannesburg (JNB) to London Heathrow (LHR)",
            subtitle = "Long-haul international return itinerary with concierge seat & visa check",
            location = "Johannesburg -> London",
            providerName = "Global Aviation Concierge",
            basePriceCents = 1_650_000L,
            serviceFeeCents = 65_000L,
            unitLabel = "per traveller",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "Economy / Premium / Business",
            imageKey = "flight"
        ),
        CatalogService(
            id = "svc_hotel_waterfront",
            category = ServiceCategory.HOTEL.name,
            title = "V&A Waterfront Harbour Suite Hotel",
            subtitle = "5-star coastal harbour rooms with breakfast & Table Mountain views",
            location = "Cape Town, Western Cape",
            providerName = "Cape Harbour Hospitality",
            basePriceCents = 420_000L,
            serviceFeeCents = 18_000L,
            unitLabel = "per night",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "Up to 4 guests per suite",
            imageKey = "stay"
        ),
        CatalogService(
            id = "svc_bnb_franschhoek",
            category = ServiceCategory.GUESTHOUSE_BNB.name,
            title = "Franschhoek Vineyard Manor B&B",
            subtitle = "Boutique Cape Dutch guesthouse with farm breakfast and garden terrace",
            location = "Franschhoek, Winelands",
            providerName = "Winelands Manor Collection",
            basePriceCents = 215_000L,
            serviceFeeCents = 12_000L,
            unitLabel = "per night",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "2 guests per suite",
            imageKey = "stay"
        ),
        CatalogService(
            id = "svc_car_suv_cpt",
            category = ServiceCategory.CAR_RENTAL.name,
            title = "Executive SUV / Safari 4x4 Rental",
            subtitle = "Unlimited km option, super cover waiver & airport meet-and-greet",
            location = "CPT / JNB / DUR Airports",
            providerName = "SA Fleet Concierge",
            basePriceCents = 145_000L,
            serviceFeeCents = 9_500L,
            unitLabel = "per day",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "5 seats + 4 suitcases",
            imageKey = "hero"
        ),
        CatalogService(
            id = "svc_conf_sandton",
            category = ServiceCategory.CONFERENCE_VENUE.name,
            title = "Sandton Executive Summit Hall",
            subtitle = "Full-day corporate conference suite with 4K AV, fibre & catering",
            location = "Sandton Central, Johannesburg",
            providerName = "Sandton Corporate Venues",
            basePriceCents = 1_850_000L,
            serviceFeeCents = 55_000L,
            unitLabel = "per day",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "40 - 150 delegates",
            imageKey = "venue"
        ),
        CatalogService(
            id = "svc_meet_umhlanga",
            category = ServiceCategory.MEETING_SPACE.name,
            title = "Umhlanga Oceanfront Boardroom",
            subtitle = "Private executive meeting suite with video conferencing & barista service",
            location = "Umhlanga Ridge, Durban",
            providerName = "KZN Executive Spaces",
            basePriceCents = 480_000L,
            serviceFeeCents = 15_000L,
            unitLabel = "per session",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "Up to 16 executives",
            imageKey = "venue"
        ),
        CatalogService(
            id = "svc_hol_kruger",
            category = ServiceCategory.HOLIDAY_ACCOMMODATION.name,
            title = "Kruger Bushveld Private Safari Villa",
            subtitle = "Self-catering or chef-hosted luxury reserve lodge with game deck",
            location = "Hoedspruit / Greater Kruger",
            providerName = "Lowveld Reserve Stays",
            basePriceCents = 690_000L,
            serviceFeeCents = 30_000L,
            unitLabel = "per night",
            supplierConfirmationRequired = true,
            active = true,
            capacityLabel = "Up to 8 guests",
            imageKey = "stay"
        )
    )
}
