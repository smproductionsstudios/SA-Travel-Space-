package com.example.data.model

enum class ServiceCategory(
    val displayName: String,
    val shortLabel: String,
    val requiresDeparture: Boolean,
    val defaultSupplierConfirmation: Boolean,
    val imageKey: String,
    val requirementPrompt: String
) {
    DOMESTIC_FLIGHT(
        displayName = "Domestic Flights",
        shortLabel = "SA Flights",
        requiresDeparture = true,
        defaultSupplierConfirmation = true,
        imageKey = "flight",
        requirementPrompt = "Cabin class, baggage allowance & preferred airline"
    ),
    INTERNATIONAL_FLIGHT(
        displayName = "International Flights",
        shortLabel = "Int'l Flights",
        requiresDeparture = true,
        defaultSupplierConfirmation = true,
        imageKey = "flight",
        requirementPrompt = "Cabin class, transit preferences & passport/visa notes"
    ),
    HOTEL(
        displayName = "Hotels",
        shortLabel = "Hotels",
        requiresDeparture = false,
        defaultSupplierConfirmation = true,
        imageKey = "stay",
        requirementPrompt = "Room count, bed configuration & board basis (B&B / Half-board)"
    ),
    GUESTHOUSE_BNB(
        displayName = "Guesthouses & B&Bs",
        shortLabel = "Guesthouses",
        requiresDeparture = false,
        defaultSupplierConfirmation = true,
        imageKey = "stay",
        requirementPrompt = "Suite type, breakfast dietary notes & late arrival"
    ),
    CAR_RENTAL(
        displayName = "Car Rentals",
        shortLabel = "Car Rental",
        requiresDeparture = true,
        defaultSupplierConfirmation = true,
        imageKey = "hero",
        requirementPrompt = "Vehicle class (SUV / Sedan / 4x4), transmission & insurance"
    ),
    CONFERENCE_VENUE(
        displayName = "Conference Venues",
        shortLabel = "Conferences",
        requiresDeparture = false,
        defaultSupplierConfirmation = true,
        imageKey = "venue",
        requirementPrompt = "Delegate seating layout, AV/streaming & catering package"
    ),
    MEETING_SPACE(
        displayName = "Meeting Spaces",
        shortLabel = "Meetings",
        requiresDeparture = false,
        defaultSupplierConfirmation = true,
        imageKey = "venue",
        requirementPrompt = "Boardroom capacity, screen/VC setup & refreshments"
    ),
    HOLIDAY_ACCOMMODATION(
        displayName = "Holiday Accommodation",
        shortLabel = "Holiday Stays",
        requiresDeparture = false,
        defaultSupplierConfirmation = true,
        imageKey = "stay",
        requirementPrompt = "Villa/chalet bedrooms, self-catering & transfer needs"
    );

    companion object {
        fun fromRaw(raw: String?): ServiceCategory =
            entries.firstOrNull { it.name == raw } ?: HOTEL
    }
}

enum class BookingStatus(val label: String) {
    PENDING("Pending"),
    AWAITING_PAYMENT("Awaiting Payment"),
    AWAITING_SUPPLIER_CONFIRMATION("Awaiting Supplier Confirmation"),
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled"),
    EXPIRED("Expired"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentStatus(val label: String) {
    UNPAID("Unpaid"),
    DEPOSIT_PAID("Deposit Paid"),
    PARTIALLY_PAID("Partially Paid"),
    FULLY_PAID("Fully Paid"),
    FAILED("Failed"),
    REFUND_PENDING("Refund Pending"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class PaymentOption(val label: String, val subtitle: String) {
    FULL_PAYMENT("Full Payment", "Settle 100% of your booking total now via SA gateway"),
    DEPOSIT_PAYMENT("Deposit Payment", "Pay the configured deposit now and settle balance before deadline"),
    RESERVE_NOW_PAY_LATER("Reserve Now, Pay Later", "Hold your booking reference until the reservation expiry deadline");

    companion object {
        fun fromRaw(raw: String?): PaymentOption =
            entries.firstOrNull { it.name == raw } ?: FULL_PAYMENT
    }
}

enum class PaymentGateway(val displayName: String) {
    PAYFAST("PayFast (ZAR EFT / Card / SnapScan)"),
    YOCO("Yoco Online Checkout (ZAR Card / Apple Pay)");

    companion object {
        fun fromRaw(raw: String?): PaymentGateway =
            entries.firstOrNull { it.name == raw } ?: PAYFAST
    }
}

enum class PreferredContact(val label: String) {
    EMAIL("Email"),
    WHATSAPP("WhatsApp"),
    PHONE("Phone");

    companion object {
        fun fromRaw(raw: String?): PreferredContact =
            entries.firstOrNull { it.name == raw } ?: EMAIL
    }
}
