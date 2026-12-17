package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AuditLog
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.CatalogService
import com.example.data.model.CustomerEnquiry
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.PlatformSettings
import com.example.data.model.RefundRecord
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.BookingPricingCalculator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val conciergeRepository: ConciergeRepository = ConciergeRepository(db, auth)
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Administrator must be signed in.")

    fun observeAllCustomers(): Flow<List<UserProfile>> = observeCollection("users", UserProfile::class.java)
    fun observeAllBookings(): Flow<List<Booking>> = observeCollection("bookings", Booking::class.java)
    fun observeAllPayments(): Flow<List<PaymentRecord>> = observeCollection("payments", PaymentRecord::class.java)
    fun observeAllTransactions(): Flow<List<PaymentTransaction>> = observeCollection("paymentTransactions", PaymentTransaction::class.java)
    fun observeAllRefunds(): Flow<List<RefundRecord>> = observeCollection("refunds", RefundRecord::class.java)
    fun observeAllEnquiries(): Flow<List<CustomerEnquiry>> = observeCollection("enquiries", CustomerEnquiry::class.java)
    fun observeAuditLogs(): Flow<List<AuditLog>> = observeCollection("auditLogs", AuditLog::class.java)

    private fun <T : Any> observeCollection(path: String, clazz: Class<T>): Flow<List<T>> = flow {
        val uid = requireAdminUid()
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        val path = "platformSettings/config"
        return try {
            val adminUid = requireAdminUid()
            require(settings.depositPercent in 10L..90L) { "Deposit percentage must be between 10% and 90%." }
            require(settings.reservationExpiryHours in 1L..720L) { "Reservation expiry must be 1 to 720 hours." }
            require(settings.paymentDeadlineHours in 1L..720L) { "Payment deadline must be 1 to 720 hours." }
            require(settings.cancellationWindowHours in 0L..720L) { "Cancellation window must be 0 to 720 hours." }

            val payload = mapOf(
                "depositPercent" to settings.depositPercent,
                "reservationExpiryHours" to settings.reservationExpiryHours,
                "paymentDeadlineHours" to settings.paymentDeadlineHours,
                "cancellationWindowHours" to settings.cancellationWindowHours,
                "defaultGateway" to settings.defaultGateway,
                "gatewayMode" to settings.gatewayMode,
                "whatsappNumber" to settings.whatsappNumber.trim().take(32),
                "supportEmail" to settings.supportEmail.trim().take(160),
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            logAdminAudit(adminUid, "UPDATE_SETTINGS", "platformSettings", "config", "Updated deposit=${settings.depositPercent}%, expiry=${settings.reservationExpiryHours}h")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun publishDefaultCatalogIfEmpty(): Result<Int> {
        return try {
            val adminUid = requireAdminUid()
            val existing = db.collection("catalogServices").limit(1).get().await()
            if (!existing.isEmpty) return Result.success(0)

            var count = 0
            CatalogDefaults.defaultServices.forEach { svc ->
                val payload = mapOf(
                    "category" to svc.category,
                    "title" to svc.title,
                    "subtitle" to svc.subtitle,
                    "location" to svc.location,
                    "providerName" to svc.providerName,
                    "basePriceCents" to svc.basePriceCents,
                    "serviceFeeCents" to svc.serviceFeeCents,
                    "unitLabel" to svc.unitLabel,
                    "supplierConfirmationRequired" to svc.supplierConfirmationRequired,
                    "active" to svc.active,
                    "capacityLabel" to svc.capacityLabel,
                    "imageKey" to svc.imageKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("catalogServices").document(svc.id).set(payload).await()
                count++
            }
            logAdminAudit(adminUid, "SEED_CATALOG", "catalogServices", "batch", "Published $count default SA travel services")
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "catalogServices")
            Result.failure(e)
        }
    }

    suspend fun upsertCatalogService(service: CatalogService): Result<Unit> {
        var path = "catalogServices"
        return try {
            val adminUid = requireAdminUid()
            val docRef = if (service.id.isBlank()) {
                db.collection("catalogServices").document()
            } else {
                db.collection("catalogServices").document(service.id)
            }
            path = docRef.path
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "category" to service.category,
                    "title" to service.title.trim().take(140),
                    "subtitle" to service.subtitle.trim().take(240),
                    "location" to service.location.trim().take(120),
                    "providerName" to service.providerName.trim().take(120),
                    "basePriceCents" to service.basePriceCents,
                    "serviceFeeCents" to service.serviceFeeCents,
                    "unitLabel" to service.unitLabel.trim().take(40),
                    "supplierConfirmationRequired" to service.supplierConfirmationRequired,
                    "active" to service.active,
                    "capacityLabel" to service.capacityLabel.trim().take(80),
                    "imageKey" to service.imageKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "category" to service.category,
                    "title" to service.title.trim().take(140),
                    "subtitle" to service.subtitle.trim().take(240),
                    "location" to service.location.trim().take(120),
                    "providerName" to service.providerName.trim().take(120),
                    "basePriceCents" to service.basePriceCents,
                    "serviceFeeCents" to service.serviceFeeCents,
                    "unitLabel" to service.unitLabel.trim().take(40),
                    "supplierConfirmationRequired" to service.supplierConfirmationRequired,
                    "active" to service.active,
                    "capacityLabel" to service.capacityLabel.trim().take(80),
                    "imageKey" to service.imageKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            logAdminAudit(adminUid, "UPSERT_SERVICE", "catalogServices", docRef.id, "Updated ${service.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBookingStatusByAdmin(
        booking: Booking,
        newStatus: BookingStatus,
        adminNotes: String?
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            val adminUid = requireAdminUid()
            val updates = buildMap<String, Any> {
                put("bookingStatus", newStatus.name)
                if (newStatus == BookingStatus.CONFIRMED) {
                    put("supplierConfirmedBy", adminUid)
                }
                adminNotes?.trim()?.take(600)?.takeIf { it.isNotEmpty() }?.let {
                    put("adminNotes", it)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.document(path).update(updates).await()

            conciergeRepository.recordNotification(
                userId = booking.userId,
                bookingId = booking.id,
                eventType = "BOOKING_STATUS_${newStatus.name}",
                recipient = booking.customerEmail,
                subject = "Booking ${booking.bookingReference} Update: ${newStatus.label}",
                body = "Your booking ${booking.bookingReference} (${booking.serviceTitle}) status is now ${newStatus.label}. ${adminNotes.orEmpty()}"
            )
            logAdminAudit(adminUid, "BOOKING_${newStatus.name}", "bookings", booking.id, "Changed ${booking.bookingReference} to ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyPaymentSettlementByAdmin(
        payment: PaymentRecord,
        booking: Booking,
        gatewayTxReference: String
    ): Result<Unit> {
        val paymentPath = "payments/${payment.id}"
        return try {
            val adminUid = requireAdminUid()
            require(payment.status == "PENDING_VERIFICATION") {
                "Payment ${payment.id} has already been processed (${payment.status})."
            }
            require(gatewayTxReference.trim().length >= 3) {
                "Provide the verified gateway transaction reference."
            }

            // Duplicate transaction check
            val duplicateTx = db.collection("paymentTransactions")
                .whereEqualTo("gatewayTxId", gatewayTxReference.trim())
                .limit(1)
                .get()
                .await()
            require(duplicateTx.isEmpty) {
                "Duplicate gateway transaction reference detected ($gatewayTxReference)."
            }

            val grandTotal = BookingPricingCalculator.calculateGrandTotalCents(booking.totalAmountCents, booking.serviceFeeCents)
            val newPaid = (booking.amountPaidCents + payment.amountCents).coerceAtMost(grandTotal)
            val newBalance = BookingPricingCalculator.calculateBalanceDueCents(grandTotal, newPaid)
            val (nextBookingStatus, nextPaymentStatus) = BookingPricingCalculator.computeReconciledStatuses(booking, newPaid)

            db.document(paymentPath).update(
                mapOf(
                    "status" to "VERIFIED",
                    "gatewayReference" to gatewayTxReference.trim().take(128),
                    "verifiedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val txRef = db.collection("paymentTransactions").document()
            txRef.set(
                mapOf(
                    "userId" to booking.userId,
                    "bookingId" to booking.id,
                    "paymentId" to payment.id,
                    "gateway" to payment.gateway,
                    "eventType" to "ADMIN_RECONCILED_SETTLEMENT",
                    "gatewayTxId" to gatewayTxReference.trim().take(128),
                    "amountCents" to payment.amountCents,
                    "currency" to "ZAR",
                    "signatureVerified" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "amountPaidCents" to newPaid,
                    "balanceDueCents" to newBalance,
                    "paymentStatus" to nextPaymentStatus.name,
                    "bookingStatus" to nextBookingStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            conciergeRepository.recordNotification(
                userId = booking.userId,
                bookingId = booking.id,
                eventType = "PAYMENT_RECEIVED",
                recipient = booking.customerEmail,
                subject = "Payment Receipt ${booking.bookingReference} (${BookingPricingCalculator.formatZar(payment.amountCents)})",
                body = "Payment of ${BookingPricingCalculator.formatZar(payment.amountCents)} via ${payment.gateway} (Ref: ${gatewayTxReference.trim()}) is verified. Balance due: ${BookingPricingCalculator.formatZar(newBalance)}."
            )
            logAdminAudit(adminUid, "PAYMENT_VERIFIED", "payments", payment.id, "Verified ${BookingPricingCalculator.formatZar(payment.amountCents)} for ${booking.bookingReference}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, paymentPath)
            Result.failure(e)
        }
    }

    suspend fun processRefundByAdmin(
        refund: RefundRecord,
        booking: Booking?,
        approve: Boolean,
        gatewayRefundId: String
    ): Result<Unit> {
        val path = "refunds/${refund.id}"
        return try {
            val adminUid = requireAdminUid()
            val nextRefundStatus = if (approve) "REFUNDED" else "REJECTED"

            val updates = buildMap<String, Any> {
                put("status", nextRefundStatus)
                put("processedBy", adminUid)
                if (gatewayRefundId.isNotBlank()) put("gatewayRefundId", gatewayRefundId.trim().take(128))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.document(path).update(updates).await()

            if (approve && booking != null) {
                db.collection("bookings").document(booking.id).update(
                    mapOf(
                        "paymentStatus" to PaymentStatus.REFUNDED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            conciergeRepository.recordNotification(
                userId = refund.userId,
                bookingId = refund.bookingId,
                eventType = if (approve) "REFUND_PROCESSED" else "REFUND_REJECTED",
                recipient = booking?.customerEmail ?: refund.userId,
                subject = "Refund Update for ${refund.bookingReference}",
                body = "Your refund request (${BookingPricingCalculator.formatZar(refund.amountCents)}) status is now $nextRefundStatus."
            )
            logAdminAudit(adminUid, "REFUND_$nextRefundStatus", "refunds", refund.id, "Processed refund for ${refund.bookingReference}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToEnquiry(
        enquiry: CustomerEnquiry,
        response: String,
        newStatus: String
    ): Result<Unit> {
        val path = "enquiries/${enquiry.id}"
        return try {
            val adminUid = requireAdminUid()
            require(response.trim().length >= 3) { "Response cannot be blank." }
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "adminResponse" to response.trim().take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminAudit(adminUid, "ENQUIRY_RESPONSE", "enquiries", enquiry.id, "Responded to enquiry '${enquiry.subject}'")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun logAdminAudit(
        adminUid: String,
        action: String,
        targetCollection: String,
        targetId: String,
        summary: String
    ) {
        try {
            db.collection("auditLogs").document().set(
                mapOf(
                    "actorUid" to adminUid,
                    "actorRole" to "ADMIN",
                    "action" to action.take(80),
                    "targetCollection" to targetCollection.take(60),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "auditLogs")
        }
    }
}
