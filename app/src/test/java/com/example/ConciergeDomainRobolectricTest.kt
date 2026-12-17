package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.PaymentOption
import com.example.data.model.PaymentStatus
import com.example.data.model.ServiceCategory
import com.example.domain.BookingPricingCalculator
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConciergeDomainRobolectricTest {

    @Test
    fun `app branding and database config resources resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SA Travel", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `all 8 travel categories map safely with enum fallback`() {
        assertEquals(8, ServiceCategory.entries.size)
        assertEquals(ServiceCategory.DOMESTIC_FLIGHT, ServiceCategory.fromRaw("DOMESTIC_FLIGHT"))
        assertEquals(ServiceCategory.HOTEL, ServiceCategory.fromRaw("UNKNOWN_FUTURE_CATEGORY"))
    }

    @Test
    fun `deposit and grand total calculations in ZAR cents are accurate`() {
        val grandTotal = BookingPricingCalculator.calculateGrandTotalCents(
            basePriceCents = 420_000L,
            serviceFeeCents = 18_000L
        )
        assertEquals(438_000L, grandTotal)

        val deposit30 = BookingPricingCalculator.calculateDepositCents(grandTotal, 30L)
        assertEquals(131_400L, deposit30)

        val balance = BookingPricingCalculator.calculateBalanceDueCents(grandTotal, deposit30)
        assertEquals(306_600L, balance)

        assertEquals("R 4,380.00", BookingPricingCalculator.formatZar(grandTotal))
    }

    @Test
    fun `reserve now pay later generates reservation reference and expiry deadline`() {
        val now = 1_700_000_000_000L
        val terms = BookingPricingCalculator.computeInitialBookingTerms(
            paymentOption = PaymentOption.RESERVE_NOW_PAY_LATER,
            supplierConfirmationRequired = true,
            baseAmountCents = 500_000L,
            serviceFeeCents = 25_000L,
            depositPercent = 25L,
            reservationExpiryHours = 48L,
            paymentDeadlineHours = 72L,
            nowMillis = now
        )

        assertTrue(terms.bookingReference.startsWith("SAT-2026-"))
        assertNotNull(terms.reservationReference)
        assertTrue(terms.reservationReference!!.startsWith("RES-2026-"))
        assertEquals(BookingStatus.AWAITING_SUPPLIER_CONFIRMATION, terms.bookingStatus)
        assertEquals(PaymentStatus.UNPAID, terms.paymentStatus)
        assertEquals(525_000L, terms.balanceDueCents)
        assertEquals(now + 48L * 3_600_000L, terms.reservationExpiresAt!!.toDate().time)
    }

    @Test
    fun `full payment option has null reservation expiry and unpaid initial status until webhook verifies`() {
        val terms = BookingPricingCalculator.computeInitialBookingTerms(
            paymentOption = PaymentOption.FULL_PAYMENT,
            supplierConfirmationRequired = false,
            baseAmountCents = 200_000L,
            serviceFeeCents = 10_000L,
            depositPercent = 30L,
            reservationExpiryHours = 48L,
            paymentDeadlineHours = 72L
        )
        assertNull(terms.reservationReference)
        assertNull(terms.reservationExpiresAt)
        assertEquals(PaymentStatus.UNPAID, terms.paymentStatus)
        assertEquals(BookingStatus.AWAITING_PAYMENT, terms.bookingStatus)
    }

    @Test
    fun `payment reconciliation separates deposit, partial, and full settlement statuses`() {
        val booking = Booking(
            id = "b1",
            totalAmountCents = 400_000L,
            serviceFeeCents = 20_000L,
            depositRequiredCents = 126_000L,
            supplierConfirmationRequired = true,
            supplierConfirmedBy = null
        )

        val (b1, p1) = BookingPricingCalculator.computeReconciledStatuses(booking, 50_000L)
        assertEquals(PaymentStatus.PARTIALLY_PAID, p1)
        assertEquals(BookingStatus.AWAITING_SUPPLIER_CONFIRMATION, b1)

        val (b2, p2) = BookingPricingCalculator.computeReconciledStatuses(booking, 126_000L)
        assertEquals(PaymentStatus.DEPOSIT_PAID, p2)
        assertEquals(BookingStatus.AWAITING_SUPPLIER_CONFIRMATION, b2)

        val confirmedSupplierBooking = booking.copy(supplierConfirmedBy = "admin_1")
        val (b3, p3) = BookingPricingCalculator.computeReconciledStatuses(confirmedSupplierBooking, 420_000L)
        assertEquals(PaymentStatus.FULLY_PAID, p3)
        assertEquals(BookingStatus.CONFIRMED, b3)
    }

    @Test
    fun `unpaid reservation expiry and cancellation eligibility rules work correctly`() {
        val now = 1_800_000_000_000L
        val expiredBooking = Booking(
            bookingStatus = BookingStatus.AWAITING_PAYMENT.name,
            amountPaidCents = 0L,
            reservationExpiresAt = Timestamp(Date(now - 60_000L))
        )
        assertTrue(BookingPricingCalculator.isReservationExpired(expiredBooking, now))
        assertTrue(BookingPricingCalculator.isBookingCancellable(expiredBooking))

        val cancelledBooking = expiredBooking.copy(bookingStatus = BookingStatus.CANCELLED.name)
        assertFalse(BookingPricingCalculator.isBookingCancellable(cancelledBooking))
        assertFalse(BookingPricingCalculator.isReservationExpired(cancelledBooking, now))
    }
}
