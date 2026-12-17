package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.gateway.CheckoutLaunchResult
import com.example.data.gateway.NotificationDispatcher
import com.example.data.gateway.SouthAfricanPaymentGatewayAdapter
import com.example.data.model.AuditLog
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.CatalogService
import com.example.data.model.CustomerEnquiry
import com.example.data.model.NotificationRecord
import com.example.data.model.PaymentGateway
import com.example.data.model.PaymentOption
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentStatus
import com.example.data.model.PaymentTransaction
import com.example.data.model.PlatformSettings
import com.example.data.model.PreferredContact
import com.example.data.model.RefundRecord
import com.example.data.model.ServiceCategory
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

data class BookingSubmissionInput(
    val serviceCategory: ServiceCategory,
    val serviceId: String?,
    val serviceTitle: String,
    val customerName: String,
    val customerEmail: String,
    val customerPhone: String,
    val departureLocation: String,
    val destination: String,
    val checkInDate: String,
    val checkOutDate: String,
    val adults: Long,
    val children: Long,
    val roomOrVehicleRequirements: String,
    val specialRequests: String,
    val supplierConfirmationRequired: Boolean,
    val paymentOption: PaymentOption,
    val baseAmountCents: Long,
    val serviceFeeCents: Long
)

data class PaymentInitiationResult(
    val paymentId: String,
    val launchResult: CheckoutLaunchResult
)

class ConciergeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val gatewayAdapter: SouthAfricanPaymentGatewayAdapter = SouthAfricanPaymentGatewayAdapter(),
    private val notificationDispatcher: NotificationDispatcher = NotificationDispatcher()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun getGatewayConfigStatus() = gatewayAdapter.getConfigStatus()

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeIsAdmin(userId: String, email: String?, emailVerified: Boolean): Flow<Boolean> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val isBootstrapAdmin = emailVerified &&
            email.equals("sandilemasukuproductions@gmail.com", ignoreCase = true)
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snapshot -> isBootstrapAdmin || snapshot.exists() }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observePlatformSettings(): Flow<PlatformSettings> = flow {
        val uid = requireUserId()
        val path = "platformSettings/config"
        emitAll(
            db.collection("platformSettings").document("config")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformSettings(id = "config")
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeCatalogServices(): Flow<List<CatalogService>> = flow {
        val uid = requireUserId()
        val path = "catalogServices"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        CatalogService::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (items.isEmpty()) CatalogDefaults.defaultServices else items
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyBookings(userId: String): Flow<List<Booking>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyPayments(userId: String): Flow<List<PaymentRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "payments"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyTransactions(userId: String): Flow<List<PaymentTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "paymentTransactions"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PaymentTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyRefunds(userId: String): Flow<List<RefundRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "refunds"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RefundRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyNotifications(userId: String): Flow<List<NotificationRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(NotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMyEnquiries(userId: String): Flow<List<CustomerEnquiry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "enquiries"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomerEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        preferredContact: PreferredContact,
        popiaConsent: Boolean,
        passportOrIdHint: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser ?: error("User must be signed in")
            val uid = user.uid
            val cleanName = fullName.trim()
            val cleanEmail = email.trim()
            val cleanPhone = phoneNumber.trim()
            require(cleanName.length in 2..120) { "Full name must be 2 to 120 characters." }
            require(cleanEmail.length in 3..160 && cleanEmail.contains("@")) { "Enter a valid email address." }
            require(cleanPhone.length in 5..32) { "Enter a valid phone number." }
            require(popiaConsent) { "Please accept POPIA privacy consent to register your profile." }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            val cleanHint = passportOrIdHint?.trim()?.take(60)?.takeIf { it.isNotEmpty() }

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "email" to cleanEmail,
                    "phoneNumber" to cleanPhone,
                    "emailVerified" to user.isEmailVerified,
                    "popiaConsent" to true,
                    "preferredContact" to preferredContact.name,
                    "passportOrIdHint" to cleanHint,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()

                recordNotification(
                    userId = uid,
                    bookingId = null,
                    eventType = "REGISTRATION",
                    recipient = cleanEmail,
                    subject = "Welcome to SA Travel Space Concierge",
                    body = "Dear $cleanName, your SA Travel Space Concierge account is registered with verified Google identity (${user.email ?: cleanEmail})."
                )
            } else {
                val updatePayload = buildMap<String, Any> {
                    put("fullName", cleanName)
                    put("email", cleanEmail)
                    put("phoneNumber", cleanPhone)
                    put("emailVerified", user.isEmailVerified)
                    put("popiaConsent", popiaConsent)
                    put("preferredContact", preferredContact.name)
                    if (cleanHint != null) put("passportOrIdHint", cleanHint)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitBooking(
        input: BookingSubmissionInput,
        settings: PlatformSettings
    ): Result<Booking> {
        var docPath = "bookings"
        return try {
            val uid = requireUserId()
            require(input.serviceTitle.trim().length in 2..160) { "Service title is required." }
            require(input.customerName.trim().length in 2..120) { "Customer name is required." }
            require(input.customerEmail.trim().length in 3..160) { "Customer email is required." }
            require(input.customerPhone.trim().length in 5..32) { "Customer phone number is required." }
            require(input.destination.trim().length in 2..120) { "Destination is required." }
            require(input.checkInDate.trim().length in 8..20) { "Check-in / departure date is required." }
            require(input.checkOutDate.trim().length in 8..20) { "Check-out / return date is required." }
            require(input.adults in 1L..200L) { "At least 1 adult traveller is required." }
            require(input.children in 0L..100L) { "Invalid children count." }

            val terms = BookingPricingCalculator.computeInitialBookingTerms(
                paymentOption = input.paymentOption,
                supplierConfirmationRequired = input.supplierConfirmationRequired,
                baseAmountCents = input.baseAmountCents,
                serviceFeeCents = input.serviceFeeCents,
                depositPercent = settings.depositPercent,
                reservationExpiryHours = settings.reservationExpiryHours,
                paymentDeadlineHours = settings.paymentDeadlineHours
            )

            val docRef = db.collection("bookings").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "bookingReference" to terms.bookingReference,
                "reservationReference" to terms.reservationReference,
                "serviceCategory" to input.serviceCategory.name,
                "serviceId" to input.serviceId?.takeIf { it.isNotBlank() },
                "serviceTitle" to input.serviceTitle.trim().take(160),
                "customerName" to input.customerName.trim().take(120),
                "customerEmail" to input.customerEmail.trim().take(160),
                "customerPhone" to input.customerPhone.trim().take(32),
                "departureLocation" to input.departureLocation.trim().take(120),
                "destination" to input.destination.trim().take(120),
                "checkInDate" to input.checkInDate.trim().take(20),
                "checkOutDate" to input.checkOutDate.trim().take(20),
                "adults" to input.adults,
                "children" to input.children,
                "roomOrVehicleRequirements" to input.roomOrVehicleRequirements.trim().take(300),
                "specialRequests" to input.specialRequests.trim().take(600),
                "supplierConfirmationRequired" to input.supplierConfirmationRequired,
                "bookingStatus" to terms.bookingStatus.name,
                "paymentStatus" to terms.paymentStatus.name,
                "paymentOption" to input.paymentOption.name,
                "totalAmountCents" to input.baseAmountCents,
                "serviceFeeCents" to input.serviceFeeCents,
                "depositRequiredCents" to terms.depositRequiredCents,
                "amountPaidCents" to 0L,
                "balanceDueCents" to terms.balanceDueCents,
                "currency" to "ZAR",
                "reservationExpiresAt" to terms.reservationExpiresAt,
                "paymentDeadlineAt" to terms.paymentDeadlineAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            recordAuditLog(
                actorUid = uid,
                actorRole = "CUSTOMER",
                action = "BOOKING_SUBMITTED",
                targetCollection = "bookings",
                targetId = docRef.id,
                summary = "Submitted ${terms.bookingReference} (${input.serviceCategory.name}) for ${BookingPricingCalculator.formatZar(terms.grandTotalCents)}"
            )

            recordNotification(
                userId = uid,
                bookingId = docRef.id,
                eventType = if (input.paymentOption == PaymentOption.RESERVE_NOW_PAY_LATER) "RESERVATION_SUBMITTED" else "BOOKING_SUBMITTED",
                recipient = input.customerEmail.trim(),
                subject = "Booking Reference ${terms.bookingReference} — ${input.serviceTitle.trim()}",
                body = "Your booking ${terms.bookingReference} (${BookingPricingCalculator.formatZar(terms.grandTotalCents)}) has been received. Status: ${terms.bookingStatus.label}. Supplier availability confirmation is required prior to final ticketing."
            )

            val created = docRef.get().await()
                .toObject(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: Booking(
                    id = docRef.id,
                    userId = uid,
                    bookingReference = terms.bookingReference,
                    reservationReference = terms.reservationReference,
                    serviceCategory = input.serviceCategory.name,
                    serviceTitle = input.serviceTitle.trim(),
                    bookingStatus = terms.bookingStatus.name,
                    paymentStatus = terms.paymentStatus.name,
                    totalAmountCents = input.baseAmountCents,
                    serviceFeeCents = input.serviceFeeCents,
                    depositRequiredCents = terms.depositRequiredCents,
                    balanceDueCents = terms.balanceDueCents
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun initiateGatewayPayment(
        booking: Booking,
        gateway: PaymentGateway,
        paymentType: String,
        amountCents: Long
    ): Result<PaymentInitiationResult> {
        var docPath = "payments"
        return try {
            val user = auth.currentUser ?: error("User must be signed in")
            val uid = user.uid
            require(booking.userId == uid) { "Cannot initiate payment for another customer's booking." }
            require(amountCents > 0L && amountCents <= booking.balanceDueCents) {
                "Payment amount must be positive and not exceed balance due (${BookingPricingCalculator.formatZar(booking.balanceDueCents)})."
            }
            require(BookingPricingCalculator.isBookingCancellable(booking)) {
                "Cannot pay for a cancelled, expired, or completed booking."
            }

            // Duplicate-payment protection: reuse or block concurrent identical pending attempt
            val idempotencyKey = "IDEM-${booking.id}-${paymentType}-${amountCents}"
            val existingPending = db.collection("payments")
                .whereEqualTo("userId", uid)
                .whereEqualTo("bookingId", booking.id)
                .whereEqualTo("idempotencyKey", idempotencyKey)
                .whereEqualTo("status", "PENDING_VERIFICATION")
                .get()
                .await()

            val paymentDocRef = if (!existingPending.isEmpty) {
                existingPending.documents.first().reference
            } else {
                db.collection("payments").document().also { ref ->
                    docPath = ref.path
                    val payload = mapOf(
                        "userId" to uid,
                        "bookingId" to booking.id,
                        "bookingReference" to booking.bookingReference,
                        "gateway" to gateway.name,
                        "paymentType" to paymentType,
                        "amountCents" to amountCents,
                        "currency" to "ZAR",
                        "status" to "PENDING_VERIFICATION",
                        "idempotencyKey" to idempotencyKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    ref.set(payload).await()
                }
            }

            val idToken = user.getIdToken(false).await().token.orEmpty()
            val launchResult = gatewayAdapter.initiateCheckout(
                gateway = gateway,
                idToken = idToken,
                paymentId = paymentDocRef.id,
                bookingId = booking.id,
                bookingReference = booking.bookingReference,
                paymentType = paymentType,
                amountCents = amountCents,
                customerName = booking.customerName,
                customerEmail = booking.customerEmail,
                idempotencyKey = idempotencyKey
            )

            recordAuditLog(
                actorUid = uid,
                actorRole = "CUSTOMER",
                action = "PAYMENT_INITIATED",
                targetCollection = "payments",
                targetId = paymentDocRef.id,
                summary = "Initiated ${gateway.name} checkout (${BookingPricingCalculator.formatZar(amountCents)}) for ${booking.bookingReference}"
            )

            Result.success(PaymentInitiationResult(paymentDocRef.id, launchResult))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelEligibleBooking(booking: Booking, reason: String): Result<Unit> {
        var docPath = "bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            require(booking.userId == uid) { "Cannot cancel another customer's booking." }
            require(BookingPricingCalculator.isBookingCancellable(booking)) {
                "This booking is no longer eligible for cancellation."
            }

            val docRef = db.collection("bookings").document(booking.id)
            val updates = buildMap<String, Any> {
                put("bookingStatus", BookingStatus.CANCELLED.name)
                if (booking.amountPaidCents > 0L) {
                    put("paymentStatus", PaymentStatus.REFUND_PENDING.name)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()

            if (booking.amountPaidCents > 0L) {
                val refundRef = db.collection("refunds").document()
                val refundPayload = mapOf(
                    "userId" to uid,
                    "bookingId" to booking.id,
                    "bookingReference" to booking.bookingReference,
                    "paymentId" to "REF-${booking.id.take(16)}",
                    "amountCents" to booking.amountPaidCents,
                    "reason" to reason.trim().ifBlank { "Customer cancellation within policy" }.take(400),
                    "status" to "REFUND_PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                refundRef.set(refundPayload).await()
            }

            recordNotification(
                userId = uid,
                bookingId = booking.id,
                eventType = "BOOKING_CANCELLED",
                recipient = booking.customerEmail,
                subject = "Booking Cancelled: ${booking.bookingReference}",
                body = "Your booking ${booking.bookingReference} has been cancelled. ${if (booking.amountPaidCents > 0L) "A refund request for ${BookingPricingCalculator.formatZar(booking.amountPaidCents)} has been logged for gateway processing." else ""}"
            )

            recordAuditLog(
                actorUid = uid,
                actorRole = "CUSTOMER",
                action = "BOOKING_CANCELLED",
                targetCollection = "bookings",
                targetId = booking.id,
                summary = "Customer cancelled ${booking.bookingReference}"
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun expireUnpaidReservationIfDue(booking: Booking): Result<Unit> {
        val docPath = "bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            if (booking.userId != uid || !BookingPricingCalculator.isReservationExpired(booking)) {
                return Result.success(Unit)
            }
            db.collection("bookings").document(booking.id).update(
                mapOf(
                    "bookingStatus" to BookingStatus.EXPIRED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitEnquiry(
        customerName: String,
        customerEmail: String,
        bookingReference: String?,
        subject: String,
        message: String
    ): Result<Unit> {
        var docPath = "enquiries"
        return try {
            val uid = requireUserId()
            require(subject.trim().length in 3..160) { "Subject must be 3 to 160 characters." }
            require(message.trim().length in 5..1500) { "Message must be 5 to 1500 characters." }

            val docRef = db.collection("enquiries").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "customerName" to customerName.trim().take(120),
                "customerEmail" to customerEmail.trim().take(160),
                "bookingReference" to bookingReference?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                "subject" to subject.trim().take(160),
                "message" to message.trim().take(1500),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordNotification(
        userId: String,
        bookingId: String?,
        eventType: String,
        recipient: String,
        subject: String,
        body: String
    ) {
        try {
            val token = auth.currentUser?.getIdToken(false)?.await()?.token
            val outcome = notificationDispatcher.dispatchEmailIfConfigured(
                idToken = token,
                recipient = recipient,
                subject = subject,
                body = body,
                eventType = eventType,
                bookingReference = bookingId
            )
            val docRef = db.collection("notifications").document()
            val payload = mapOf(
                "userId" to userId,
                "bookingId" to bookingId,
                "channel" to "EMAIL",
                "eventType" to eventType,
                "recipient" to recipient.take(160),
                "subject" to subject.take(180),
                "body" to body.take(2000),
                "deliveryStatus" to outcome.deliveryStatus,
                "providerMessageId" to outcome.providerMessageId,
                "errorMessage" to outcome.errorMessage,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
        }
    }

    private suspend fun recordAuditLog(
        actorUid: String,
        actorRole: String,
        action: String,
        targetCollection: String,
        targetId: String,
        summary: String
    ) {
        try {
            val docRef = db.collection("auditLogs").document()
            val payload = mapOf(
                "actorUid" to actorUid,
                "actorRole" to actorRole,
                "action" to action.take(80),
                "targetCollection" to targetCollection.take(60),
                "targetId" to targetId.take(128),
                "summary" to summary.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "auditLogs")
        }
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
