package com.example.domain

import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.PaymentOption
import com.example.data.model.PaymentStatus
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

data class ComputedBookingTerms(
    val bookingReference: String,
    val reservationReference: String?,
    val bookingStatus: BookingStatus,
    val paymentStatus: PaymentStatus,
    val grandTotalCents: Long,
    val depositRequiredCents: Long,
    val balanceDueCents: Long,
    val reservationExpiresAt: Timestamp?,
    val paymentDeadlineAt: Timestamp?
)

object BookingPricingCalculator {

    fun calculateGrandTotalCents(basePriceCents: Long, serviceFeeCents: Long): Long {
        require(basePriceCents >= 0L) { "Base price must be non-negative" }
        require(serviceFeeCents >= 0L) { "Service fee must be non-negative" }
        return basePriceCents + serviceFeeCents
    }

    fun calculateDepositCents(grandTotalCents: Long, depositPercent: Long): Long {
        require(grandTotalCents >= 0L) { "Grand total must be non-negative" }
        val clampedPercent = depositPercent.coerceIn(10L, 90L)
        return ((grandTotalCents.toDouble() * clampedPercent) / 100.0).roundToLong()
    }

    fun calculateBalanceDueCents(grandTotalCents: Long, amountPaidCents: Long): Long {
        return (grandTotalCents - amountPaidCents).coerceAtLeast(0L)
    }

    fun generateReference(prefix: String = "SAT"): String {
        val token = UUID.randomUUID().toString()
            .replace("-", "")
            .uppercase(Locale.US)
            .take(6)
        return "$prefix-2026-$token"
    }

    fun computeInitialBookingTerms(
        paymentOption: PaymentOption,
        supplierConfirmationRequired: Boolean,
        baseAmountCents: Long,
        serviceFeeCents: Long,
        depositPercent: Long,
        reservationExpiryHours: Long,
        paymentDeadlineHours: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): ComputedBookingTerms {
        val grandTotal = calculateGrandTotalCents(baseAmountCents, serviceFeeCents)
        val depositRequired = calculateDepositCents(grandTotal, depositPercent)

        val initialBookingStatus = when {
            supplierConfirmationRequired && paymentOption == PaymentOption.RESERVE_NOW_PAY_LATER ->
                BookingStatus.AWAITING_SUPPLIER_CONFIRMATION
            paymentOption == PaymentOption.RESERVE_NOW_PAY_LATER ->
                BookingStatus.AWAITING_PAYMENT
            else ->
                BookingStatus.AWAITING_PAYMENT
        }

        val reservationRef = if (paymentOption == PaymentOption.RESERVE_NOW_PAY_LATER) {
            generateReference("RES")
        } else {
            null
        }

        val expiryTimestamp = if (paymentOption == PaymentOption.RESERVE_NOW_PAY_LATER) {
            Timestamp(Date(nowMillis + reservationExpiryHours.coerceAtLeast(1L) * 3_600_000L))
        } else {
            null
        }

        val deadlineHours = if (paymentOption == PaymentOption.RESERVE_NOW_PAY_LATER) {
            reservationExpiryHours
        } else {
            paymentDeadlineHours
        }
        val paymentDeadline = Timestamp(Date(nowMillis + deadlineHours.coerceAtLeast(1L) * 3_600_000L))

        return ComputedBookingTerms(
            bookingReference = generateReference("SAT"),
            reservationReference = reservationRef,
            bookingStatus = initialBookingStatus,
            paymentStatus = PaymentStatus.UNPAID,
            grandTotalCents = grandTotal,
            depositRequiredCents = depositRequired,
            balanceDueCents = grandTotal,
            reservationExpiresAt = expiryTimestamp,
            paymentDeadlineAt = paymentDeadline
        )
    }

    fun computeReconciledStatuses(
        booking: Booking,
        newTotalPaidCents: Long
    ): Pair<BookingStatus, PaymentStatus> {
        val grandTotal = calculateGrandTotalCents(booking.totalAmountCents, booking.serviceFeeCents)
        val clampedPaid = newTotalPaidCents.coerceAtLeast(0L)

        val nextPaymentStatus = when {
            clampedPaid <= 0L -> PaymentStatus.UNPAID
            clampedPaid >= grandTotal -> PaymentStatus.FULLY_PAID
            clampedPaid >= booking.depositRequiredCents && booking.depositRequiredCents > 0L ->
                PaymentStatus.DEPOSIT_PAID
            else -> PaymentStatus.PARTIALLY_PAID
        }

        val nextBookingStatus = when {
            BookingStatus.fromRaw(booking.bookingStatus) == BookingStatus.CANCELLED ->
                BookingStatus.CANCELLED
            BookingStatus.fromRaw(booking.bookingStatus) == BookingStatus.COMPLETED ->
                BookingStatus.COMPLETED
            booking.supplierConfirmationRequired && booking.supplierConfirmedBy.isNullOrBlank() ->
                BookingStatus.AWAITING_SUPPLIER_CONFIRMATION
            nextPaymentStatus == PaymentStatus.FULLY_PAID ->
                BookingStatus.CONFIRMED
            nextPaymentStatus == PaymentStatus.DEPOSIT_PAID ->
                BookingStatus.CONFIRMED
            else -> BookingStatus.AWAITING_PAYMENT
        }

        return nextBookingStatus to nextPaymentStatus
    }

    fun isBookingCancellable(booking: Booking): Boolean {
        val status = BookingStatus.fromRaw(booking.bookingStatus)
        return status != BookingStatus.CANCELLED &&
            status != BookingStatus.COMPLETED &&
            status != BookingStatus.EXPIRED
    }

    fun isReservationExpired(booking: Booking, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val status = BookingStatus.fromRaw(booking.bookingStatus)
        val expiresAt = booking.reservationExpiresAt?.toDate()?.time ?: return false
        return (status == BookingStatus.PENDING ||
            status == BookingStatus.AWAITING_PAYMENT ||
            status == BookingStatus.AWAITING_SUPPLIER_CONFIRMATION) &&
            booking.amountPaidCents == 0L &&
            nowMillis > expiresAt
    }

    fun formatZar(cents: Long): String {
        val randValue = cents / 100.0
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "R ${formatter.format(randValue)}"
    }
}
