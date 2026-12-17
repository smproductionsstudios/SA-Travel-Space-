package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val emailVerified: Boolean = false,
    val popiaConsent: Boolean = false,
    val preferredContact: String = PreferredContact.EMAIL.name,
    val passportOrIdHint: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAccount(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val grantedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val depositPercent: Long = 30L,
    val reservationExpiryHours: Long = 48L,
    val paymentDeadlineHours: Long = 72L,
    val cancellationWindowHours: Long = 24L,
    val defaultGateway: String = PaymentGateway.PAYFAST.name,
    val gatewayMode: String = "SANDBOX",
    val whatsappNumber: String = "+27000000000",
    val supportEmail: String = "concierge@satravelspace.co.za",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CatalogService(
    @DocumentId val id: String = "",
    val category: String = ServiceCategory.HOTEL.name,
    val title: String = "",
    val subtitle: String = "",
    val location: String = "",
    val providerName: String = "",
    val basePriceCents: Long = 0L,
    val serviceFeeCents: Long = 0L,
    val unitLabel: String = "per booking",
    val supplierConfirmationRequired: Boolean = true,
    val active: Boolean = true,
    val capacityLabel: String = "",
    val imageKey: String = "stay",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingReference: String = "",
    val reservationReference: String? = null,
    val serviceCategory: String = ServiceCategory.HOTEL.name,
    val serviceId: String? = null,
    val serviceTitle: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val customerPhone: String = "",
    val departureLocation: String = "",
    val destination: String = "",
    val checkInDate: String = "",
    val checkOutDate: String = "",
    val adults: Long = 1L,
    val children: Long = 0L,
    val roomOrVehicleRequirements: String = "",
    val specialRequests: String = "",
    val supplierConfirmationRequired: Boolean = true,
    val bookingStatus: String = BookingStatus.PENDING.name,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val paymentOption: String = PaymentOption.FULL_PAYMENT.name,
    val totalAmountCents: Long = 0L,
    val serviceFeeCents: Long = 0L,
    val depositRequiredCents: Long = 0L,
    val amountPaidCents: Long = 0L,
    val balanceDueCents: Long = 0L,
    val currency: String = "ZAR",
    val reservationExpiresAt: Timestamp? = null,
    val paymentDeadlineAt: Timestamp? = null,
    val supplierConfirmedBy: String? = null,
    val adminNotes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingId: String = "",
    val bookingReference: String = "",
    val gateway: String = PaymentGateway.PAYFAST.name,
    val paymentType: String = "FULL_PAYMENT",
    val amountCents: Long = 0L,
    val currency: String = "ZAR",
    val status: String = "PENDING_VERIFICATION",
    val idempotencyKey: String = "",
    val gatewayReference: String? = null,
    val checkoutUrl: String? = null,
    val verifiedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingId: String = "",
    val paymentId: String = "",
    val gateway: String = PaymentGateway.PAYFAST.name,
    val eventType: String = "",
    val gatewayTxId: String = "",
    val amountCents: Long = 0L,
    val currency: String = "ZAR",
    val signatureVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RefundRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingId: String = "",
    val bookingReference: String = "",
    val paymentId: String = "",
    val amountCents: Long = 0L,
    val reason: String = "",
    val status: String = "REFUND_PENDING",
    val gatewayRefundId: String? = null,
    val processedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingId: String? = null,
    val channel: String = "EMAIL",
    val eventType: String = "",
    val recipient: String = "",
    val subject: String = "",
    val body: String = "",
    val deliveryStatus: String = "PROVIDER_UNCONFIGURED",
    val providerMessageId: String? = null,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerEnquiry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val bookingReference: String? = null,
    val subject: String = "",
    val message: String = "",
    val status: String = "OPEN",
    val adminResponse: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorRole: String = "CUSTOMER",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
